package com.moadakku.chat.dto;

import java.util.List;

// items: 오래된 메시지부터 순서대로
// beforeMessageId: 이전 대화를 더 불러올 때 쓰는 값. 더 없으면 null
public record ChatMessagePageResponseDto(List<ChatMessageResponseDto> items, Integer beforeMessageId) {
}
