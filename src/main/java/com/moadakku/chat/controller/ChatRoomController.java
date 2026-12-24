package com.moadakku.chat.controller;

import com.moadakku.chat.dto.ChatMessagePageResponseDto;
import com.moadakku.chat.dto.ChatRoomCreateRequestDto;
import com.moadakku.chat.dto.ChatRoomCreateResponseDto;
import com.moadakku.chat.dto.ChatRoomOpenResult;
import com.moadakku.chat.dto.ChatRoomResponseDto;
import com.moadakku.chat.service.ChatService;
import com.moadakku.comment.dto.PageResponseDto;
import com.moadakku.common.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import com.moadakku.chat.dto.ChatReadResponseDto;
import org.springframework.messaging.simp.SimpMessagingTemplate;

// 채팅방 API
@RestController
@RequestMapping("/api/chat/rooms")
@RequiredArgsConstructor
public class ChatRoomController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;   // 추가

    // 방 열기: 새로 만들면 201, 기존 방이면 200
    @PostMapping
    public ResponseEntity<ChatRoomCreateResponseDto> openRoom(
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody ChatRoomCreateRequestDto request) {

        ChatRoomOpenResult result = chatService.openRoom(principal.getUserId(), request.userId());
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(new ChatRoomCreateResponseDto(result.chatId()));
    }

    // 내 채팅방 목록
    @GetMapping
    public PageResponseDto<ChatRoomResponseDto> getRooms(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {

        return PageResponseDto.from(chatService.getRooms(principal.getUserId(), page, size));
    }

    // 이전 대화 조회
    @GetMapping("/{chatId}/messages")
    public ChatMessagePageResponseDto getMessages(
        @AuthenticationPrincipal UserPrincipal principal,
        @PathVariable Integer chatId,
        @RequestParam(required = false) Integer beforeMessageId,
        @RequestParam(defaultValue = "20") int size) {

        return chatService.getMessages(chatId, principal.getUserId(), beforeMessageId, size);
    }

    // 읽음 처리: 돌려줄 내용이 없어서 204
    // 읽음 처리: 새로 읽은 메시지가 있으면 보낸 사람에게 바로 알린다
    @PatchMapping("/{chatId}/read")
    public ResponseEntity<Void> markAsRead(
        @AuthenticationPrincipal UserPrincipal principal,
        @PathVariable Integer chatId) {

        int readCount = chatService.markAsRead(chatId, principal.getUserId());
        if (readCount > 0) {
            String otherName = chatService.getOtherUsername(chatId, principal.getUserId());
            messagingTemplate.convertAndSendToUser(
                otherName, "/queue/read", new ChatReadResponseDto(chatId));
        }
        return ResponseEntity.noContent().build();
    }
}
