package com.moadakku.subscription.dto;

import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

// 내 구독 상태
public record SubscriptionResponseDto(
    SubscriptionStatus status,
    String plan,
    OffsetDateTime periodStart,
    OffsetDateTime periodEnd,
    OffsetDateTime nextChargeAt,
    boolean autoRenew,
    OffsetDateTime graceUntil,
    boolean plusEligible
) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int BILLING_HOUR = 10;   // 정기결제는 오전 10시

    public static SubscriptionResponseDto from(Subscription subscription) {
        boolean plus = subscription.canUsePlus();
        // 다음 결제일은 구독 중일 때만 보여준다
        LocalDateTime nextChargeAt = subscription.getStatus() == SubscriptionStatus.ACTIVE
            ? subscription.getNextPaymentDate().atTime(BILLING_HOUR, 0) : null;

        return new SubscriptionResponseDto(
            subscription.getStatus(),
            plus ? "PLUS" : "FREE",
            toSeoul(subscription.getStartAt()),
            toSeoul(subscription.getEndAt()),
            toSeoul(nextChargeAt),
            subscription.isAutoRenew(),
            toSeoul(subscription.getGraceEndAt()),
            plus
        );
    }

    // 구독한 적 없는 회원
    public static SubscriptionResponseDto none() {
        return new SubscriptionResponseDto(null, "FREE", null, null, null, false, null, false);
    }

    private static OffsetDateTime toSeoul(LocalDateTime time) {
        return time == null ? null : time.atZone(SEOUL).toOffsetDateTime();
    }
}
