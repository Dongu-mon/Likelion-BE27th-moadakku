package com.moadakku.payment.dto;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.enums.PaymentStatus;

import java.time.OffsetDateTime;
import java.time.ZoneId;

// 결제 확인 결과
public record SubscriptionPaymentConfirmResponseDto(
    Integer paymentId, PaymentStatus status, OffsetDateTime periodEnd) {

    public static SubscriptionPaymentConfirmResponseDto from(Payment payment) {
        return new SubscriptionPaymentConfirmResponseDto(
            payment.getId(),
            payment.getStatus(),
            payment.getSubscription().getEndAt().atZone(ZoneId.of("Asia/Seoul")).toOffsetDateTime());
    }
}
