package com.moadakku.notification.event;

import com.moadakku.chat.service.ChatService;
import com.moadakku.sns.service.SocialService;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

// 커밋 후 실행되는 리스너 확인용이라 @Transactional 롤백 대신 직접 삭제
@SpringBootTest
class SocialNotificationIntegrationTest {

    @Autowired @Qualifier("notificationExecutor") private ThreadPoolTaskExecutor notificationExecutor;
    @Autowired private SocialService socialService;
    @Autowired private ChatService chatService;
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
        waitForNotifications();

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

    // 서로 동시에 보내도 교착 없이 각자 하나씩만 저장
    @RepeatedTest(5)
    void 메시지를_동시에_보내도_안_읽은_채팅_알림은_하나다() throws Exception {
        Integer chatId = chatService.openRoom(me.getId(), other.getId()).chatId();
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            for (User sender : List.of(me, me, other, other)) {
                results.add(executor.submit(() -> {
                    start.await();
                    return chatService.sendMessage(chatId, sender.getId(), "안녕");
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(20, TimeUnit.SECONDS);
            }
        }

        assertThat(List.of(countUnread(me), countUnread(other))).containsExactly(1, 1);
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
        waitForNotifications();
        // sourceId가 같고 유형만 다른 경우
        jdbc.update("UPDATE notification SET source_id = ? WHERE receiver_id = ?", chatId, other.getId());

        chatService.markAsRead(chatId, other.getId());

        assertThat(countUnread(other)).isEqualTo(1);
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
    // 알림은 따로 만든 스레드에서 저장되므로, 그 스레드의 일이 다 끝날 때까지 기다린 뒤 확인한다
    private void waitForNotifications() {
        await().atMost(Duration.ofSeconds(5)).until(() ->
            notificationExecutor.getActiveCount() == 0
                && notificationExecutor.getThreadPoolExecutor().getQueue().isEmpty());
    }
}
