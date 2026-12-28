package com.moadakku.chat.service;

import com.moadakku.chat.dto.ChatMessagePageResponseDto;
import com.moadakku.chat.dto.ChatMessageResponseDto;
import com.moadakku.chat.dto.ChatRoomOpenResult;
import com.moadakku.chat.dto.ChatRoomResponseDto;
import com.moadakku.chat.entity.Chat;
import com.moadakku.chat.entity.ChatMsg;
import com.moadakku.chat.enums.ChatMsgStatus;
import com.moadakku.chat.repository.ChatMsgRepository;
import com.moadakku.chat.repository.ChatRepository;
import com.moadakku.notification.event.NotificationEvent;
import com.moadakku.notification.service.NotificationService;
import com.moadakku.sns.repository.BlockRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.chat.dto.ChatMemberResponseDto;
import com.moadakku.chat.dto.ChatRoomDetailDto;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatService {

    private final ChatRepository chatRepository;
    private final ChatMsgRepository chatMsgRepository;
    private final UserRepository userRepository;
    private final BlockRepository blockRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    // 1. 채팅방 열기: 있으면 그 방을, 없으면 새로 만든다
    @Transactional
    public ChatRoomOpenResult openRoom(Integer userId, Integer otherId) {
        if (userId.equals(otherId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "나와는 채팅할 수 없습니다.");
        }


        // 동시에 방을 열어도 하나만 생기도록 ID가 작은 회원의 행을 먼저 잠근다
        User first = userRepository.findByIdForUpdate(Math.min(userId, otherId))
            .orElseThrow(this::userNotFound);
        User second = userRepository.findById(Math.max(userId, otherId))
            .orElseThrow(this::userNotFound);

        // 정지되거나 탈퇴한 회원과는 채팅할 수 없다
        User other = first.getId().equals(otherId) ? first : second;
        if (other.getStatus() != UserStatus.ACTIVE) {
            throw userNotFound();
        }

        // 차단한 사이면 채팅할 수 없다
        if (blockRepository.existsBetween(userId, otherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "채팅할 수 없는 회원입니다.");
        }

        return chatRepository.findByUser1_IdAndUser2_Id(first.getId(), second.getId())
            .map(chat -> new ChatRoomOpenResult(chat.getId(), false))
            .orElseGet(() -> {
                Chat chat = chatRepository.save(new Chat(first, second));
                return new ChatRoomOpenResult(chat.getId(), true);
            });
    }

    // 2. 내 채팅방 목록
    public Page<ChatRoomResponseDto> getRooms(Integer userId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), limitSize(size));
        return chatRepository.findMyChats(userId, pageable)
            .map(chat -> ChatRoomResponseDto.of(chat, userId));
    }

    // 채팅방 화면 정보
    public ChatRoomDetailDto getRoom(Integer chatId, Integer userId) {
        User other = getMyChat(chatId, userId).getOtherMember(userId);
        return new ChatRoomDetailDto(
            chatId, ChatMemberResponseDto.from(other), other.getStatus() == UserStatus.ACTIVE);
    }

    // 3. 메시지 저장
    @Transactional
    public ChatMessageResponseDto sendMessage(Integer chatId, Integer senderId, String content) {
        Chat chat = getMyChat(chatId, senderId);
        User receiver = chat.getOtherMember(senderId);
        User sender = chat.getOtherMember(receiver.getId());   // 상대의 상대 = 나

        if (sender.getStatus() != UserStatus.ACTIVE || receiver.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "메시지를 보낼 수 없는 대화입니다.");
        }

        // 채팅방을 만든 뒤에 차단했어도 보낼 수 없다
        if (blockRepository.existsBetween(senderId, receiver.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "메시지를 보낼 수 없는 대화입니다.");
        }

        String text = content.strip();   // 앞뒤 공백 제거

        // 방을 먼저 수정하고 메시지를 저장한다(순서 중요)
        chatRepository.updateLastMessage(chatId, text, LocalDateTime.now());
        ChatMsg message = chatMsgRepository.save(new ChatMsg(chat, sender, text));
        eventPublisher.publishEvent(NotificationEvent.chat(message));

        return ChatMessageResponseDto.from(message);
    }

    // 4. 이전 대화 조회
    public ChatMessagePageResponseDto getMessages(Integer chatId, Integer userId,
                                                  Integer beforeMessageId, int size) {
        getMyChat(chatId, userId);   // 참여자가 아니면 여기서 막힌다

        int limit = limitSize(size);
        // 더 있는지 알기 위해 한 개 더 조회한다
        List<ChatMsg> found = chatMsgRepository.findMessages(
            chatId, ChatMsgStatus.ACTIVE, beforeMessageId, PageRequest.of(0, limit + 1));

        boolean hasMore = found.size() > limit;

        List<ChatMessageResponseDto> items = found.stream()
            .limit(limit)
            .map(ChatMessageResponseDto::from)
            .toList()
            .reversed();

        return new ChatMessagePageResponseDto(items, hasMore ? items.getFirst().messageId() : null);
    }

    // 읽음 처리
    @Transactional
    public int markAsRead(Integer chatId, Integer userId) {
        getMyChat(chatId, userId);
        notificationService.markChatAsRead(userId, chatId);
        return chatMsgRepository.markAsRead(chatId, userId);
    }
    // 상대의 로그인 이름. 실시간으로 전달할 때 쓴다
    public String getOtherUsername(Integer chatId, Integer userId) {
        Chat chat = getMyChat(chatId, userId);
        return new UserPrincipal(chat.getOtherMember(userId)).getUsername();
    }

    // ---------- 아래는 이 클래스 안에서만 쓰는 메서드 ----------

    // 방을 찾고, 내가 참여한 방인지 확인
    // 방을 찾고, 내가 참여한 방인지와 차단한 사이가 아닌지 확인
    private Chat getMyChat(Integer chatId, Integer userId) {
        Chat chat = chatRepository.findWithMembersById(chatId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "채팅방이 존재하지 않습니다."));
        if (!chat.hasMember(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "참여 중인 채팅방이 아닙니다.");
        }
        if (blockRepository.existsBetween(userId, chat.getOtherMember(userId).getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "대화할 수 없는 채팅방입니다.");
        }
        return chat;
    }

    // 한 번에 1~50개까지만 조회
    private int limitSize(int size) {
        return Math.clamp(size, 1, 50);
    }

    private ResponseStatusException userNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다.");
    }
}
