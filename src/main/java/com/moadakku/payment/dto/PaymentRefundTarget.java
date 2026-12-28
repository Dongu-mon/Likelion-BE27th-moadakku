package com.moadakku.payment.dto;

import com.moadakku.payment.entity.Payment;

// 토스에 환불을 요청할 때 필요한 값
public record PaymentRefundTarget(Integer paymentId, String paymentKey, String orderId) {

    public static PaymentRefundTarget from(Payment payment) {
        return new PaymentRefundTarget(payment.getId(), payment.getPaymentKey(), payment.getOrderId());
    }
}
