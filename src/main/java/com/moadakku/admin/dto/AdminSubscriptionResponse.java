package com.moadakku.admin.dto;

import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 관리자 구독 내역 한 줄. 결제 수단 정보는 담지 않는다
public record AdminSubscriptionResponse(
    Integer subscriptionId,
    Integer userId,
    String loginId,      // 카카오 가입 회원은 null
    String nickname,
    SubscriptionStatus status,
    LocalDateTime startAt,
    LocalDateTime endAt,
    LocalDate nextPaymentDate,
    boolean autoRenew
) {

    public static AdminSubscriptionResponse from(Subscription s) {
        return new AdminSubscriptionResponse(s.getId(), s.getUser().getId(), s.getUser().getLoginId(),
            s.getUser().getNickname(), s.getStatus(), s.getStartAt(), s.getEndAt(), s.getNextPaymentDate(),
            s.isAutoRenew());
    }
}
