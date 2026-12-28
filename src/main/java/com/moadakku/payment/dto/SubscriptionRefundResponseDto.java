package com.moadakku.payment.dto;

import com.moadakku.payment.entity.PaymentHistory;
import com.moadakku.payment.enums.PaymentStatus;

import java.time.OffsetDateTime;
import java.time.ZoneId;

// 환불 결과
public record SubscriptionRefundResponseDto(
    Integer paymentId, PaymentStatus refundStatus, OffsetDateTime refundedAt) {

    public static SubscriptionRefundResponseDto from(PaymentHistory refund) {
        return new SubscriptionRefundResponseDto(
            refund.getPayment().getId(),
            refund.getStatus(),
            refund.getCreatedAt().atZone(ZoneId.of("Asia/Seoul")).toOffsetDateTime());
    }
}
