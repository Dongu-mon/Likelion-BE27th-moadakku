package com.moadakku.payment.dto;

import com.moadakku.payment.entity.PaymentMethod;
import com.moadakku.payment.enums.CardCompany;

// 화면에 보여줄 등록 카드 (빌링키는 제외)
public record PaymentCardDto(String company, String lastNumber) {

    public static PaymentCardDto from(PaymentMethod card) {
        String number = card.getCardNumber() == null ? "" : card.getCardNumber();
        return new PaymentCardDto(
            CardCompany.labelOf(card.getCardCompany()),
            number.substring(Math.max(0, number.length() - 4)));   // 토스가 일부를 *로 가린 번호
    }
}
