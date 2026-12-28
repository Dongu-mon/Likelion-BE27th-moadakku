package com.moadakku.notification.event;

import com.moadakku.chat.repository.ChatRepository;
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
import org.springframework.scheduling.annotation.Async;

// 이벤트를 받아 회원 조회 후 알림 서비스 호출
@Component
public class NotificationEventListener {

    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final ChatRepository chatRepository;
    private final SsePublisher ssePublisher;

    public NotificationEventListener(NotificationService notificationService, UserRepository userRepository,
                                     ChatRepository chatRepository, SsePublisher ssePublisher) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.chatRepository = chatRepository;
        this.ssePublisher = ssePublisher;
    }

    // 채팅 알림은 바로 저장한다. 메시지를 실시간으로 보내기 전에 저장돼야 채팅방을 보고 있는 회원의 읽음 처리와 순서가 맞는다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,
        condition = "#event.code() == T(com.moadakku.notification.enums.NotificationTypeCode).CHAT")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handleChat(NotificationEvent event) {
        // 같은 방 알림의 중복 저장 방지. 다른 조회보다 먼저 잠가야 앞에서 저장된 알림이 보임
        chatRepository.findByIdForUpdate(event.sourceId());
        save(event);
    }

    // 나머지 알림은 알림 전용 스레드에서 저장한다. 요청이 DB 연결을 두 개 잡지 않게 해서 몰려도 연결이 모자라지 않는다
    @Async("notificationExecutor") //비동기 설정
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,
        condition = "#event.code() != T(com.moadakku.notification.enums.NotificationTypeCode).CHAT")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handle(NotificationEvent event) {
        save(event);
    }

    private void save(NotificationEvent event) {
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
