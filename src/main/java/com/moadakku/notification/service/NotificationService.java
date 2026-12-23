package com.moadakku.notification.service;

import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.entity.NotificationSetting;
import com.moadakku.notification.entity.NotificationType;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.repository.NotificationRepository;
import com.moadakku.notification.repository.NotificationSettingRepository;
import com.moadakku.notification.repository.NotificationTypeRepository;
import com.moadakku.user.entity.User;
import lombok.RequiredArgsConstructor;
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

    private static final int PAGE_SIZE = 20;

    private final NotificationRepository notificationRepository;
    private final NotificationTypeRepository notificationTypeRepository;
    private final NotificationSettingRepository notificationSettingRepository;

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

        NotificationType type = notificationTypeRepository.findByCode(code)
            .orElseThrow(() -> new IllegalStateException("등록되지 않은 알림 유형입니다: " + code));
        notificationRepository.save(new Notification(receiver, sender, type, sourceId, content));
    }

    // 내 알림 목록. 최신순
    public Page<Notification> getNotifications(Integer userId, int page) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            PAGE_SIZE,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
        return notificationRepository.findAllByReceiverId(userId, pageable);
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

    // 모두 읽음 처리. 새로 읽음 처리한 개수를 돌려준다
    @Transactional
    public int markAllAsRead(Integer userId) {
        return notificationRepository.markAllAsReadByReceiverId(userId);
    }

    // 설정이 없으면 받는 것으로 본다
    private boolean isEnabled(Integer userId, NotificationTypeCode code) {
        return notificationSettingRepository.findByUserIdAndNotificationTypeCode(userId, code)
            .map(NotificationSetting::isEnabled)
            .orElse(true);
    }
}
