package com.moadakku.subscription.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.subscription.dto.SubscriptionCancelResponseDto;
import com.moadakku.subscription.dto.SubscriptionResponseDto;
import com.moadakku.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 구독 API
@RestController
@RequestMapping("/api/me/subscription")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    // 내 구독 상태 조회
    @GetMapping
    public SubscriptionResponseDto getSubscription(@AuthenticationPrincipal UserPrincipal principal) {
        return subscriptionService.getSubscription(principal.getUserId());
    }

    // 구독 해지 요청
    @PostMapping("/cancel")
    public SubscriptionCancelResponseDto cancelSubscription(@AuthenticationPrincipal UserPrincipal principal) {
        return subscriptionService.cancelSubscription(principal.getUserId());
    }
}
