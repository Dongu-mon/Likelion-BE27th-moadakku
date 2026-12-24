package com.moadakku.notification.event;

import com.moadakku.notification.dto.NotificationResponseDto;
import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.service.NotificationService;
import com.moadakku.notification.support.SsePublisher;
import com.moadakku.user.entity.User;
import com.moadakku.user.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 이벤트를 받아 회원 조회 후 알림 서비스 호출
@Component
public class NotificationEventListener {

    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final SsePublisher ssePublisher;

    public NotificationEventListener(NotificationService notificationService, UserRepository userRepository,
                                     SsePublisher ssePublisher) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.ssePublisher = ssePublisher;
    }


    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handle(NotificationEvent event) {
        User receiver = getUser(event.receiverId());
        // 시스템 알림은 보낸 사람이 없음
        User sender = event.senderId() == null ? null : getUser(event.senderId());

        notificationService.send(receiver, sender, event.code(), event.sourceId(), event.content());
    }

    // 알림 저장이 커밋된 뒤에 보낸다. 먼저 보내면 브라우저가 목록을 다시 불러도 새 알림이 안 보일 수 있다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(NotificationSavedEvent event) {
        Notification notification = event.notification();
        ssePublisher.send(notification.getReceiver().getId(), NotificationResponseDto.from(notification));
    }

    private User getUser(Integer userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new IllegalStateException("알림 대상 회원이 없습니다: " + userId));
    }
}
