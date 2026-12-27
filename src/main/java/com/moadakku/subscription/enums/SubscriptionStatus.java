package com.moadakku.subscription.enums;

public enum SubscriptionStatus {
    PENDING,            // 첫 결제 전
    ACTIVE,             // 구독 중
    CANCEL_SCHEDULED,   // 해지 예약 (기간 끝까지 이용)
    GRACE,              // 결제 실패 후 3일 유예
    EXPIRED             // 만료
}
