package com.moadakku.notification.service;

import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.entity.NotificationSetting;
import com.moadakku.notification.entity.NotificationType;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.event.NotificationSavedEvent;
import com.moadakku.notification.repository.NotificationRepository;
import com.moadakku.notification.repository.NotificationSettingRepository;
import com.moadakku.notification.repository.NotificationTypeRepository;
import com.moadakku.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

    private NotificationRepository notificationRepository;
    private NotificationTypeRepository typeRepository;
    private NotificationSettingRepository settingRepository;
    private ApplicationEventPublisher eventPublisher;
    private NotificationService service;

    private final User receiver = user(1);
    private final User sender = user(2);
    private final NotificationType type = mock(NotificationType.class);

    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        typeRepository = mock(NotificationTypeRepository.class);
        settingRepository = mock(NotificationSettingRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        service = new NotificationService(notificationRepository, typeRepository, settingRepository, eventPublisher);

        when(typeRepository.findByCode(NotificationTypeCode.COMMENT)).thenReturn(Optional.of(type));
        when(settingRepository.findByUserIdAndNotificationTypeCode(1, NotificationTypeCode.COMMENT))
            .thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("수신 설정이 없으면 읽지 않은 알림으로 저장한다")
    void send() {
        service.send(receiver, sender, NotificationTypeCode.COMMENT, 8, "새 댓글");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        Notification saved = captor.getValue();
        assertThat(saved.getReceiver()).isSameAs(receiver);
        assertThat(saved.getSender()).isSameAs(sender);
        assertThat(saved.getNotificationType()).isSameAs(type);
        assertThat(saved.getSourceId()).isEqualTo(8);
        assertThat(saved.getContent()).isEqualTo("새 댓글");
        assertThat(saved.isUnread()).isTrue();
        verify(eventPublisher).publishEvent(new NotificationSavedEvent(saved));
    }

    @Test
    @DisplayName("보낸 사람이 없는 시스템 알림도 저장한다")
    void sendSystemNotification() {
        service.send(receiver, null, NotificationTypeCode.COMMENT, null, "시스템 알림");

        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    @DisplayName("본인 행동은 본인에게 알리지 않는다")
    void doNotSendToSelf() {
        service.send(receiver, user(1), NotificationTypeCode.COMMENT, 8, "새 댓글");

        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("수신을 끈 유형은 저장하지 않는다")
    void doNotSendWhenDisabled() {
        when(settingRepository.findByUserIdAndNotificationTypeCode(1, NotificationTypeCode.COMMENT))
            .thenReturn(Optional.of(new NotificationSetting(receiver, type, false)));

        service.send(receiver, sender, NotificationTypeCode.COMMENT, 8, "새 댓글");

        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("내 알림을 읽음 처리한다")
    void markAsRead() {
        Notification notification = new Notification(receiver, sender, type, 8, "새 댓글");
        when(notificationRepository.findByIdAndReceiverId(5, 1)).thenReturn(Optional.of(notification));

        service.markAsRead(5, 1);

        assertThat(notification.isRead()).isTrue();
    }

    @Test
    @DisplayName("다른 회원의 알림을 읽음 처리하면 404로 거절한다")
    void markAsReadOfOthers() {
        when(notificationRepository.findByIdAndReceiverId(5, 2)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markAsRead(5, 2))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("읽지 않은 알림만 최신순으로 조회한다")
    void getUnreadNotifications() {
        Page<Notification> unread = new PageImpl<>(List.of(new Notification(receiver, sender, type, 8, "새 댓글")));
        when(notificationRepository.findAllByReceiverIdAndReadFalse(eq(1), any(Pageable.class))).thenReturn(unread);

        Page<Notification> result = service.getUnreadNotifications(1, 2, 10);

        assertThat(result).isSameAs(unread);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(notificationRepository).findAllByReceiverIdAndReadFalse(eq(1), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).containsExactly(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        verify(notificationRepository, never()).findAllByReceiverId(any(), any());
    }

    @Test
    @DisplayName("unreadOnly가 false면 읽은 알림까지 모두 조회한다")
    void getAllNotifications() {
        when(notificationRepository.findAllByReceiverId(eq(1), any(Pageable.class))).thenReturn(Page.empty());

        service.getNotifications(1, false, 0, 20);

        verify(notificationRepository).findAllByReceiverId(eq(1), any(Pageable.class));
        verify(notificationRepository, never()).findAllByReceiverIdAndReadFalse(any(), any());
    }

    private static User user(Integer id) {
        User user = new User("user" + id, "hash", "회원" + id, "user" + id + "@example.com");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
