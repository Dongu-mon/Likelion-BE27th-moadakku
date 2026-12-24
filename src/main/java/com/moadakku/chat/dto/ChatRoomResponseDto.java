package com.moadakku.chat.dto;

import com.moadakku.chat.entity.Chat;

import java.time.OffsetDateTime;
import java.time.ZoneId;

// 채팅방 목록의 한 줄
public record ChatRoomResponseDto(
    Integer chatId,
    ChatMemberResponseDto otherUser,
    String lastMessage,
    OffsetDateTime updatedAt
) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static ChatRoomResponseDto of(Chat chat, Integer userId) {
        return new ChatRoomResponseDto(
            chat.getId(),
            ChatMemberResponseDto.from(chat.getOtherMember(userId)),
            chat.getLastMsg(),
            chat.getUpdatedAt().atZone(SEOUL).toOffsetDateTime()
        );
    }
}
