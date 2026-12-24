package com.moadakku.chat.dto;

import jakarta.validation.constraints.NotNull;

public record ChatRoomCreateRequestDto(
    @NotNull(message = "대화할 회원을 선택해 주세요.")
    Integer userId
) {
}
