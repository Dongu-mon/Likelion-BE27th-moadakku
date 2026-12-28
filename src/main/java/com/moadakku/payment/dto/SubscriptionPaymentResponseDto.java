package com.moadakku.payment.dto;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.enums.PaymentStatus;

// 결제 요청 결과
public record SubscriptionPaymentResponseDto(Integer paymentId, Integer amount, PaymentStatus status) {

    public static SubscriptionPaymentResponseDto from(Payment payment) {
        return new SubscriptionPaymentResponseDto(payment.getId(), payment.getAmount(), payment.getStatus());
    }
}
