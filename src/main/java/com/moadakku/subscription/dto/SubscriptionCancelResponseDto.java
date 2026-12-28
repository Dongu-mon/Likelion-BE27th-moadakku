package com.moadakku.subscription.dto;

import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;

import java.time.OffsetDateTime;
import java.time.ZoneId;

// 해지 결과
public record SubscriptionCancelResponseDto(
    boolean autoRenew, OffsetDateTime periodEnd, SubscriptionStatus status) {

    public static SubscriptionCancelResponseDto from(Subscription subscription) {
        return new SubscriptionCancelResponseDto(
            subscription.isAutoRenew(),
            subscription.getEndAt().atZone(ZoneId.of("Asia/Seoul")).toOffsetDateTime(),
            subscription.getStatus());
    }
}
