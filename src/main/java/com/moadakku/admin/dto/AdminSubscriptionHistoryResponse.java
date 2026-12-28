package com.moadakku.admin.dto;

import com.moadakku.subscription.entity.SubscriptionHistory;
import com.moadakku.subscription.enums.SubscriptionStatus;

import java.time.LocalDateTime;

// 구독 상태가 바뀐 기록 한 줄
public record AdminSubscriptionHistoryResponse(SubscriptionStatus status, LocalDateTime changedAt) {

    public static AdminSubscriptionHistoryResponse from(SubscriptionHistory history) {
        return new AdminSubscriptionHistoryResponse(history.getSubscriptionStatus(), history.getCreatedAt());
    }
}
