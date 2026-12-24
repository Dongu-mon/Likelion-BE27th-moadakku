package com.moadakku.common.security;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.access.AccessDeniedException;

import java.util.Set;

// 클라이언트가 쓸 수 있는 STOMP 주소를 제한한다
public class StompDestinationInterceptor implements ChannelInterceptor {

    // 받을 수 있는 주소: 새 메시지, 읽음 알림, 오류
    private static final Set<String> SUBSCRIBE_DESTINATIONS =
        Set.of("/user/queue/chat", "/user/queue/read", "/user/queue/errors");

    // 보낼 수 있는 주소의 앞부분
    private static final String SEND_PREFIX = "/app/";

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
        StompCommand command = accessor.getCommand();
        String destination = accessor.getDestination();

        if (command == StompCommand.SUBSCRIBE
            && (destination == null || !SUBSCRIBE_DESTINATIONS.contains(destination))) {
            throw new AccessDeniedException("구독할 수 없는 주소입니다.");
        }
        if (command == StompCommand.SEND
            && (destination == null || !destination.startsWith(SEND_PREFIX))) {
            throw new AccessDeniedException("보낼 수 없는 주소입니다.");
        }
        return message;
    }
}
