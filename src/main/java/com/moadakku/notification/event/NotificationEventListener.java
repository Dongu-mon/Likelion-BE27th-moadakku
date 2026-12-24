package com.moadakku.notification.event;

import com.moadakku.notification.service.NotificationService;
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

    public NotificationEventListener(NotificationService notificationService, UserRepository userRepository) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }


    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handle(NotificationEvent event) {
        User receiver = getUser(event.receiverId());
        // 시스템 알림은 보낸 사람이 없음
        User sender = event.senderId() == null ? null : getUser(event.senderId());

        notificationService.send(receiver, sender, event.code(), event.sourceId(), event.content());
    }

    private User getUser(Integer userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new IllegalStateException("알림 대상 회원이 없습니다: " + userId));
    }
}
