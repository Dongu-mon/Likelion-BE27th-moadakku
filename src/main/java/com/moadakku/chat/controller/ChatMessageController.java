package com.moadakku.chat.controller;

import com.moadakku.chat.dto.ChatErrorResponseDto;
import com.moadakku.chat.dto.ChatMessageResponseDto;
import com.moadakku.chat.dto.ChatMessageSendRequestDto;
import com.moadakku.chat.service.ChatService;
import com.moadakku.common.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

// 실시간 메시지 송수신(STOMP)
@Slf4j
@Controller
@RequiredArgsConstructor
public class ChatMessageController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/chat/{chatId}/messages")
    public void send(@DestinationVariable Integer chatId,
                     @Valid @Payload ChatMessageSendRequestDto request,
                     Principal principal) {

        // 보낸 사람은 로그인 정보에서 꺼낸다
        UserPrincipal sender = (UserPrincipal) ((Authentication) principal).getPrincipal();
        Integer senderId = sender.getUserId();

        // 저장이 끝난 뒤 나와 상대에게 전달한다
        ChatMessageResponseDto message = chatService.sendMessage(chatId, senderId, request.content());
        String receiverName = chatService.getOtherUsername(chatId, senderId);

        messagingTemplate.convertAndSendToUser(principal.getName(), "/queue/chat", message);
        messagingTemplate.convertAndSendToUser(receiverName, "/queue/chat", message);
    }

    // 오류는 보낸 사람의 그 화면에만 알린다
    @MessageExceptionHandler
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ChatErrorResponseDto handleException(Exception exception) {
        // 우리가 던진 오류 (참여자 아님, 차단 등)
        if (exception instanceof ResponseStatusException e && e.getReason() != null) {
            return new ChatErrorResponseDto(e.getReason());
        }
        // 빈 메시지, 500자 초과
        if (exception instanceof MethodArgumentNotValidException e
            && e.getBindingResult() != null
            && e.getBindingResult().getFieldError() != null) {
            return new ChatErrorResponseDto(e.getBindingResult().getFieldError().getDefaultMessage());
        }
        log.error("채팅 메시지 처리에 실패했습니다.", exception);
        return new ChatErrorResponseDto("메시지를 보내지 못했어요. 잠시 후 다시 시도해 주세요.");
    }
}
