package com.moadakku.chat.dto;

// 채팅방 화면에 필요한 정보. sendable: 메시지를 보낼 수 있는 상대인지
public record ChatRoomDetailDto(Integer chatId, ChatMemberResponseDto otherUser, boolean sendable) {
}
