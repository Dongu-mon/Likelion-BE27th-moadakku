package com.moadakku.payment.enums;

public enum PaymentStatus {
    READY,      // 토스 승인 요청 전 (결과를 아직 모르는 상태 포함)
    PAID,
    FAILED,
    REFUNDED
}
