package com.moadakku.subscription.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.subscription.dto.SubscriptionResponseDto;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

// 구독 화면
@Controller
@RequestMapping("/plus")
@RequiredArgsConstructor
public class SubscriptionPageController {

    private final SubscriptionService subscriptionService;

    // 모꾸 플러스 안내. 이미 구독 중이면 관리 화면으로 보낸다
    @GetMapping
    public String guide(@AuthenticationPrincipal UserPrincipal principal) {
        if (subscriptionService.canUsePlus(principal.getUserId())) {
            return "redirect:/plus/manage";
        }
        return "subscription/guide";
    }

    // 구독 관리. 구독한 적이 없으면 안내 화면으로 보낸다
    @GetMapping("/manage")
    public String manage(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        SubscriptionResponseDto subscription = subscriptionService.getSubscription(principal.getUserId());
        if (subscription.status() == null || subscription.status() == SubscriptionStatus.PENDING) {
            return "redirect:/plus";
        }
        model.addAttribute("subscription", subscription);
        return "subscription/manage";
    }
}
