package com.moadakku.chat.dto;

import com.moadakku.chat.entity.ChatMsg;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public record ChatMessageResponseDto(
    Integer chatId,
    Integer messageId,
    Integer senderId,
    String content,
    boolean read,
    OffsetDateTime createdAt
) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static ChatMessageResponseDto from(ChatMsg message) {
        return new ChatMessageResponseDto(
            message.getChat().getId(),
            message.getId(),
            message.getSender().getId(),
            message.getContent(),
            message.isRead(),
            message.getCreatedAt().atZone(SEOUL).toOffsetDateTime()
        );
    }
}


