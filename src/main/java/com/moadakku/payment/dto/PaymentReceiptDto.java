package com.moadakku.payment.dto;

import com.moadakku.payment.entity.Payment;

import java.time.LocalDate;

// 결제 완료 화면에 보여줄 값
public record PaymentReceiptDto(Integer amount, PaymentCardDto card, LocalDate paidDate, LocalDate nextPaymentDate) {

    public static PaymentReceiptDto from(Payment payment) {
        return new PaymentReceiptDto(
            payment.getAmount(),
            PaymentCardDto.from(payment.getPaymentMethod()),
            payment.getApprovedAt().toLocalDate(),
            payment.getSubscription().getNextPaymentDate());
    }
}
