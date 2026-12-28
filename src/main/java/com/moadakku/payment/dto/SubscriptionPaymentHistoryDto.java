package com.moadakku.payment.dto;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.enums.PaymentStatus;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

// 결제 내역 한 건 (refundedAt은 환불하지 않았으면 null)
public record SubscriptionPaymentHistoryDto(
    Integer paymentId,
    Integer amount,
    PaymentStatus status,
    OffsetDateTime approvedAt,
    OffsetDateTime refundedAt,
    boolean refundable
) {
    public static SubscriptionPaymentHistoryDto from(Payment payment, LocalDateTime refundedAt, boolean refundable) {
        return new SubscriptionPaymentHistoryDto(
            payment.getId(),
            payment.getAmount(),
            payment.getStatus(),
            toSeoul(payment.getApprovedAt()),
            toSeoul(refundedAt),
            refundable);
    }

    private static OffsetDateTime toSeoul(LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.of("Asia/Seoul")).toOffsetDateTime();
    }
}
