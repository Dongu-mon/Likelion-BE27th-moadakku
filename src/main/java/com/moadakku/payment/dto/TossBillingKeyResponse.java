package com.moadakku.payment.dto;

// 토스 빌링키 발급 응답 중 우리가 쓰는 값
public record TossBillingKeyResponse(String billingKey, String customerKey, Card card) {

    // issuerCode는 카드사 이름이 아니라 토스가 정한 카드사 코드, number는 마스킹된 카드번호
    public record Card(String issuerCode, String number) {}
}
