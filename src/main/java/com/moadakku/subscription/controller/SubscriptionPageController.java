package com.moadakku.subscription.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.payment.service.PaymentRecordService;
import com.moadakku.subscription.dto.SubscriptionResponseDto;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.subscription.repository.SubscriptionRepository;
import com.moadakku.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

// 구독 화면
@Controller
@RequestMapping("/plus")
@RequiredArgsConstructor
public class SubscriptionPageController {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SubscriptionService subscriptionService;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRecordService paymentRecordService;

    @Value("${app.payment.client-key}")
    private String tossClientKey;

    // 모꾸 플러스 안내. 이미 구독 중이면 관리 화면으로 보낸다
    // success, fail은 토스 카드 등록창에서 돌아오는 주소
    @GetMapping({"", "/success", "/fail"})
    public String guide(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        if (subscriptionService.canUsePlus(principal.getUserId())) {
            return "redirect:/plus/manage";
        }
        model.addAttribute("tossClientKey", tossClientKey);
        model.addAttribute("customerKey", UUID.randomUUID().toString());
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
        model.addAttribute("refundGuide", subscriptionRepository.findByUser_Id(principal.getUserId())
            .filter(Subscription::canUsePlus)
            .flatMap(found -> paymentRecordService.findRefundGuide(found.getId(), LocalDateTime.now(SEOUL)))
            .orElse(null));
        return "subscription/manage";
    }
}
