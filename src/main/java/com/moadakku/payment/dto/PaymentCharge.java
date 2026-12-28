package com.moadakku.payment.dto;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.enums.PaymentStatus;

import java.time.LocalDateTime;



public record PaymentCharge(
    Integer paymentId,
    PaymentStatus status,
    String orderId,
    Integer amount,
    String billingKey,
    String customerKey,
    LocalDateTime updatedAt
) {
    public static PaymentCharge from(Payment payment) {
        return new PaymentCharge(
            payment.getId(),
            payment.getStatus(),
            payment.getOrderId(),
            payment.getAmount(),
            payment.getPaymentMethod().getBillingKey(),
            payment.getPaymentMethod().getCustomerKey(),
            payment.getUpdatedAt());
    }
}
