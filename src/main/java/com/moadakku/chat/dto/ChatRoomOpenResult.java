package com.moadakku.chat.dto;

// created: 새로 만든 방이면 true, 기존 방이면 false
public record ChatRoomOpenResult(Integer chatId, boolean created) {
}
