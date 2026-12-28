package com.moadakku.admin.dto;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.enums.PaymentStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 관리자 결제 내역 한 줄. 결제키·카드 정보는 담지 않는다 (API 명세: 민감정보 비노출)
public record AdminPaymentResponse(
    Integer paymentId,
    Integer subscriptionId,
    Integer userId,
    String nickname,
    Integer amount,
    PaymentStatus status,
    LocalDate billingDate,
    LocalDateTime approvedAt
) {

    public static AdminPaymentResponse from(Payment p) {
        return new AdminPaymentResponse(p.getId(), p.getSubscription().getId(),
            p.getSubscription().getUser().getId(), p.getSubscription().getUser().getNickname(),
            p.getAmount(), p.getStatus(), p.getBillingDate(), p.getApprovedAt());
    }
}
