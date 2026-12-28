package com.moadakku.notification.event;

import com.moadakku.chat.service.ChatService;
import com.moadakku.sns.service.SocialService;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.service.SubscriptionService;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// 커밋 후 실행되는 리스너 확인용이라 @Transactional 롤백 대신 직접 삭제
@SpringBootTest
class SocialNotificationIntegrationTest {

    @Autowired private SocialService socialService;
    @Autowired private ChatService chatService;
    @Autowired private SubscriptionService subscriptionService;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transaction;
    @Autowired private JdbcTemplate jdbc;

    private User me;
    private User other;
    private final List<String> insertedTypes = new ArrayList<>();

    @BeforeEach
    void setUp() {
        insertType("FOLLOW", "팔로우", "USER");
        insertType("CHAT", "채팅", "CHAT_ROOM");
        insertType("SUBSCRIPTION_EXPIRE", "구독 만료", null);
        transaction.executeWithoutResult(status -> {
            me = createUser();
            other = createUser();
        });
    }

    @AfterEach
    void cleanUp() {
        if (other != null && other.getId() != null) {
            Object[] ids = {me.getId(), other.getId()};
            jdbc.update("DELETE FROM notification WHERE receiver_id IN (?, ?)", ids);
            jdbc.update("DELETE FROM follow WHERE follower_id IN (?, ?)", ids);
            jdbc.update("DELETE FROM chat_msg WHERE sender_id IN (?, ?)", ids);
            jdbc.update("DELETE FROM chat WHERE user_1_id IN (?, ?)", ids);
            jdbc.update("DELETE FROM subscription_history WHERE subscription_id IN "
                + "(SELECT id FROM subscription WHERE user_id IN (?, ?))", ids);
            jdbc.update("DELETE FROM subscription WHERE user_id IN (?, ?)", ids);
            jdbc.update("DELETE FROM user WHERE id IN (?, ?)", ids);
        }
        for (String code : insertedTypes) {
            jdbc.update("DELETE FROM notification_type WHERE code = ?", code);
        }
    }

    @Test
    void 팔로우를_두_번_눌러도_알림은_한_번만_저장된다() {
        socialService.follow(me.getId(), other.getId());
        socialService.follow(me.getId(), other.getId());

        assertNotification(other, me.getId(), "FOLLOW", me.getId(), me.getNickname() + "님이 회원님을 팔로우해요.");
        assertThat(countUnread(me)).isZero();
    }

    @Test
    void 메시지를_여러_번_보내도_안_읽은_채팅_알림은_하나다() {
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();

        chatService.sendMessage(chatId, me.getId(), "안녕");
        chatService.sendMessage(chatId, me.getId(), "뭐 해?");

        assertNotification(other, me.getId(), "CHAT", chatId, me.getNickname() + "님이 메시지를 보냈어요.");
        assertThat(countUnread(me)).isZero();
    }

    @Test
    void 채팅방을_읽으면_알림도_읽음이_되고_다음_메시지는_다시_알린다() {
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();
        chatService.sendMessage(chatId, me.getId(), "안녕");

        chatService.markAsRead(chatId, me.getId());
        assertThat(countUnread(other)).isEqualTo(1);

        chatService.markAsRead(chatId, other.getId());
        assertThat(countUnread(other)).isZero();

        chatService.sendMessage(chatId, me.getId(), "또 안녕");
        assertThat(countUnread(other)).isEqualTo(1);
    }

    @Test
    void 채팅방을_읽어도_다른_알림은_그대로다() {
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();
        socialService.follow(me.getId(), other.getId());
        // sourceId가 같고 유형만 다른 경우
        jdbc.update("UPDATE notification SET source_id = ? WHERE receiver_id = ?", chatId, other.getId());

        chatService.markAsRead(chatId, other.getId());

        assertThat(countUnread(other)).isEqualTo(1);
    }

    @Test
    void 구독_기간이_끝나면_만료_알림이_한_번_저장된다() {
        Integer subscriptionId = cancelScheduledSubscription();
        LocalDateTime afterEnd = LocalDateTime.of(2027, 3, 1, 0, 0);

        // 기간이 남은 경우
        subscriptionService.expireOverdueSubscription(subscriptionId, LocalDateTime.of(2027, 2, 1, 0, 0));
        assertThat(countUnread(me)).isZero();

        subscriptionService.expireOverdueSubscription(subscriptionId, afterEnd);
        subscriptionService.expireOverdueSubscription(subscriptionId, afterEnd);

        assertNotification(me, null, "SUBSCRIPTION_EXPIRE", null, "모꾸 플러스 구독이 만료되었어요.");
    }

    @Test
    void 환불로_만료되면_만료_알림은_보내지_않는다() {
        Integer subscriptionId = cancelScheduledSubscription();

        subscriptionService.expireSubscription(subscriptionId);

        assertThat(countUnread(me)).isZero();
    }

    // 종료일 2027-02-28
    private Integer cancelScheduledSubscription() {
        Subscription subscription = subscriptionService.prepareSubscription(me.getId());
        subscriptionService.activateSubscription(subscription.getId(), LocalDateTime.of(2027, 1, 31, 15, 0));
        subscriptionService.cancelSubscription(me.getId());
        return subscription.getId();
    }

    // queryForMap은 한 건이 아니면 실패
    private void assertNotification(User receiver, Integer senderId, String code, Integer sourceId, String content) {
        Map<String, Object> row = jdbc.queryForMap("""
            SELECT n.sender_id, n.source_id, n.content, t.code
            FROM notification n JOIN notification_type t ON t.id = n.notification_type_id
            WHERE n.receiver_id = ?
            """, receiver.getId());
        assertThat(row.get("sender_id")).isEqualTo(senderId);
        assertThat(row.get("source_id")).isEqualTo(sourceId);
        assertThat(row.get("code")).isEqualTo(code);
        assertThat(row.get("content")).isEqualTo(content);
    }

    private Integer countUnread(User receiver) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notification WHERE receiver_id = ? AND is_read = 0",
            Integer.class, receiver.getId());
    }

    private void insertType(String code, String displayName, String sourceType) {
        int inserted = jdbc.update("INSERT IGNORE INTO notification_type (code, display_name, source_type) "
            + "VALUES (?, ?, ?)", code, displayName, sourceType);
        if (inserted == 1) {
            insertedTypes.add(code);
        }
    }

    private User createUser() {
        String loginId = "sn" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(loginId, "hash", loginId + "@example.com", loginId, SignupType.NORMAL);
        entityManager.persist(user);
        return user;
    }
}
