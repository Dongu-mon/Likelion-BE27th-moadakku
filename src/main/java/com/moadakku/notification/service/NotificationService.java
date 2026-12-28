package com.moadakku.notification.service;

import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.entity.NotificationSetting;
import com.moadakku.notification.entity.NotificationType;
import com.moadakku.notification.enums.NotificationCategory;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.event.NotificationSavedEvent;
import com.moadakku.notification.repository.NotificationRepository;
import com.moadakku.notification.repository.NotificationSettingRepository;
import com.moadakku.notification.repository.NotificationTypeRepository;
import com.moadakku.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationTypeRepository notificationTypeRepository;
    private final NotificationSettingRepository notificationSettingRepository;
    private final ApplicationEventPublisher eventPublisher;

    // 알림 저장. 시스템 알림은 sender를 null로 넘긴다
    @Transactional
    public void send(User receiver, User sender, NotificationTypeCode code, Integer sourceId, String content) {
        // 내 작품에 내가 댓글을 다는 경우처럼 본인 행동은 알리지 않는다
        if (sender != null && sender.getId().equals(receiver.getId())) {
            return;
        }
        if (!isEnabled(receiver.getId(), code)) {
            return;
        }
        // 채팅 알림은 방마다 안 읽은 것 하나만 유지
        if (code == NotificationTypeCode.CHAT && notificationRepository
            .existsByReceiverIdAndNotificationTypeCodeAndSourceIdAndReadFalse(receiver.getId(), code, sourceId)) {
            return;
        }

        NotificationType type = notificationTypeRepository.findByCode(code)
            .orElseThrow(() -> new IllegalStateException("등록되지 않은 알림 유형입니다: " + code));
        Notification notification = new Notification(receiver, sender, type, sourceId, content);
        notificationRepository.save(notification);
        // 커밋된 뒤 접속 중인 회원에게 실시간으로 보낸다
        eventPublisher.publishEvent(new NotificationSavedEvent(notification));
    }

    // 내 알림 목록. 최신순. unreadOnly가 true면 읽지 않은 알림만 보여 준다
    // page·size 범위는 컨트롤러에서 검증한다
    public Page<Notification> getNotifications(Integer userId, boolean unreadOnly, int page, int size) {
        if (unreadOnly) {
            return getUnreadNotifications(userId, page, size);
        }
        return notificationRepository.findAllByReceiverId(userId, latestFirst(page, size));
    }

    // 알림함 탭별 목록. category가 없으면 전체를 보여 준다
    public Page<Notification> getNotifications(Integer userId, NotificationCategory category, boolean unreadOnly,
                                               int page, int size) {
        if (category == null) {
            return getNotifications(userId, unreadOnly, page, size);
        }
        return notificationRepository.findAllByTypeCodes(userId, category.getCodes(), unreadOnly, latestFirst(page, size));
    }

    // 읽지 않은 내 알림만 최신순으로 조회한다
    public Page<Notification> getUnreadNotifications(Integer userId, int page, int size) {
        return notificationRepository.findAllByReceiverIdAndReadFalse(userId, latestFirst(page, size));
    }

    public long countUnread(Integer userId) {
        return notificationRepository.countByReceiverIdAndReadFalse(userId);
    }

    // 알림 하나 읽음 처리. 다른 회원의 알림은 없는 알림과 똑같이 404로 거절한다
    @Transactional
    public void markAsRead(Integer notificationId, Integer userId) {
        Notification notification = notificationRepository.findByIdAndReceiverId(notificationId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "알림이 존재하지 않습니다."));
        notification.markAsRead();
    }

    // 모두 읽음 처리. 처리 후 내 읽지 않은 알림 수는 0이 된다
    @Transactional
    public void markAllAsRead(Integer userId) {
        notificationRepository.markAllAsReadByReceiverId(userId);
    }

    // 채팅방을 읽을 때 그 방의 알림도 읽음 처리
    @Transactional
    public void markChatAsRead(Integer userId, Integer chatId) {
        notificationRepository.markAsReadBySource(userId, NotificationTypeCode.CHAT, chatId);
    }

    // 최신순 페이지 요청. 같은 시각에 만들어진 알림은 id가 큰 것(나중 것)을 먼저 보여 준다
    private Pageable latestFirst(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    // 설정이 없으면 받는 것으로 본다
    private boolean isEnabled(Integer userId, NotificationTypeCode code) {
        return notificationSettingRepository.findByUserIdAndNotificationTypeCode(userId, code)
            .map(NotificationSetting::isEnabled)
            .orElse(true);
    }
}
