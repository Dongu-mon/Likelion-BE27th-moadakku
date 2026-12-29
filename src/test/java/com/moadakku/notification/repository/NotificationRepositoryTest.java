package com.moadakku.notification.repository;

import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.entity.NotificationSetting;
import com.moadakku.notification.entity.NotificationType;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 로컬 MySQL(schema.sql 적용)에서 엔티티 매핑과 조회 쿼리를 확인한다. 테스트 데이터는 롤백된다.
 */
@SpringBootTest
@Transactional
class NotificationRepositoryTest {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationTypeRepository notificationTypeRepository;
    @Autowired private NotificationSettingRepository notificationSettingRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;

    private User receiver;
    private User sender;
    private NotificationType likeType;

    @BeforeEach
    void setUp() {
        // 로컬 DB에 demoData.sql의 알림 유형이 아직 없으면 테스트 안에서만 넣는다.
        jdbc.update("INSERT IGNORE INTO notification_type (code, display_name, source_type) "
                + "VALUES ('LIKE', '좋아요', 'POST')");
        receiver = insertUser();
        sender = insertUser();
        likeType = notificationTypeRepository.findByCode(NotificationTypeCode.LIKE).orElseThrow();
    }

    @Test
    void 읽지_않은_알림만_세고_조회한다() {
        Notification read = notificationRepository.save(
                new Notification(receiver, sender, likeType, 21, "작품에 좋아요를 눌렀습니다."));
        read.markAsRead();
        notificationRepository.save(new Notification(receiver, sender, likeType, 22, "작품에 좋아요를 눌렀습니다."));
        notificationRepository.save(new Notification(sender, receiver, likeType, 23, "다른 회원의 알림"));
        entityManager.flush();
        entityManager.clear();

        PageRequest page = PageRequest.of(0, 20, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Notification> all = notificationRepository.findAllByReceiverId(receiver.getId(), page);
        Page<Notification> unread = notificationRepository.findAllByReceiverIdAndReadFalse(receiver.getId(), page);

        assertThat(all.getTotalElements()).isEqualTo(2);
        assertThat(unread.getContent()).extracting(Notification::getSourceId).containsExactly(22);
        assertThat(unread.getContent().get(0).getNotificationType().getCode()).isEqualTo(NotificationTypeCode.LIKE);
        assertThat(notificationRepository.countByReceiverIdAndReadFalse(receiver.getId())).isEqualTo(1);
    }

    @Test
    void 다른_회원의_알림은_수신자_조건으로_찾을_수_없다() {
        Notification notification = notificationRepository.save(
                new Notification(receiver, sender, likeType, 21, "작품에 좋아요를 눌렀습니다."));

        assertThat(notificationRepository.findByIdAndReceiverId(notification.getId(), receiver.getId())).isPresent();
        assertThat(notificationRepository.findByIdAndReceiverId(notification.getId(), sender.getId())).isEmpty();
    }

    @Test
    void 모두_읽음은_본인_알림만_바꾼다() {
        notificationRepository.save(new Notification(receiver, null, likeType, null, "시스템 알림"));
        notificationRepository.save(new Notification(receiver, sender, likeType, 22, "작품에 좋아요를 눌렀습니다."));
        notificationRepository.save(new Notification(sender, receiver, likeType, 23, "다른 회원의 알림"));

        int updated = notificationRepository.markAllAsReadByReceiverId(receiver.getId());

        assertThat(updated).isEqualTo(2);
        assertThat(notificationRepository.countByReceiverIdAndReadFalse(receiver.getId())).isZero();
        assertThat(notificationRepository.countByReceiverIdAndReadFalse(sender.getId())).isEqualTo(1);
    }

    @Test
    void 수신_설정을_유형_코드로_찾는다() {
        NotificationSetting setting = notificationSettingRepository.save(
                new NotificationSetting(receiver, likeType, true));
        setting.disable();
        entityManager.flush();
        entityManager.clear();

        NotificationSetting found = notificationSettingRepository
                .findByUserIdAndNotificationTypeCode(receiver.getId(), NotificationTypeCode.LIKE)
                .orElseThrow();

        assertThat(found.isEnabled()).isFalse();
        assertThat(notificationSettingRepository
                .findByUserIdAndNotificationTypeCode(sender.getId(), NotificationTypeCode.LIKE)).isEmpty();
    }

    private User insertUser() {
        String key = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        jdbc.update("INSERT INTO user (login_id, password_hash, email, nickname, role, status) "
                + "VALUES (?, 'x', ?, ?, 'USER', 'ACTIVE')", "n" + key, key + "@example.test", "n" + key);
        Integer id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
        return entityManager.find(User.class, id);
    }
}
