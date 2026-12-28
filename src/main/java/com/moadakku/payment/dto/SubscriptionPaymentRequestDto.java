package com.moadakku.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 카드 등록창이 성공 주소로 넘겨준 값
public record SubscriptionPaymentRequestDto(
    @NotBlank(message = "카드 인증 정보가 없습니다.")
    @Size(max = 300, message = "카드 인증 정보가 올바르지 않습니다.")
    String authKey,

    @NotBlank(message = "고객 정보가 없습니다.")
    @Size(max = 50, message = "고객 정보가 올바르지 않습니다.")
    String customerKey
) {
}
