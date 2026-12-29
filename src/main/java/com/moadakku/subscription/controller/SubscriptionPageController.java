package com.moadakku.subscription.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.payment.dto.PaymentCardDto;
import com.moadakku.payment.dto.PaymentReceiptDto;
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
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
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

    // 최종 결제 확인. 등록한 카드가 없으면 안내 화면으로 이동
    @GetMapping("/checkout")
    public String checkout(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        if (subscriptionService.canUsePlus(principal.getUserId())) {
            return "redirect:/plus/manage";
        }
        Optional<PaymentCardDto> card = paymentRecordService.findCard(principal.getUserId());
        if (card.isEmpty()) {
            return "redirect:/plus";
        }
        model.addAttribute("card", card.get());
        model.addAttribute("price", PaymentRecordService.PLUS_PRICE);
        model.addAttribute("nextPaymentDate", LocalDate.now(SEOUL).plusMonths(1));
        return "subscription/checkout";
    }

    // 결제 완료. 보여줄 결제가 없으면 관리 화면으로 이동
    @GetMapping("/complete")
    public String complete(@RequestParam("paymentId") Integer paymentId,
                           @AuthenticationPrincipal UserPrincipal principal, Model model) {
        Optional<PaymentReceiptDto> receipt = paymentRecordService.findReceipt(principal.getUserId(), paymentId);
        if (receipt.isEmpty()) {
            return "redirect:/plus/manage";
        }
        model.addAttribute("receipt", receipt.get());
        return "subscription/complete";
    }

    // 구독 관리. 구독한 적이 없으면 안내 화면으로 보낸다
    @GetMapping("/manage")
    public String manage(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        SubscriptionResponseDto subscription = subscriptionService.getSubscription(principal.getUserId());
        if (subscription.status() == null || subscription.status() == SubscriptionStatus.PENDING) {
            return "redirect:/plus";
        }
        model.addAttribute("subscription", subscription);
        model.addAttribute("card", paymentRecordService.findCard(principal.getUserId()).orElse(null));
        model.addAttribute("price", PaymentRecordService.PLUS_PRICE);
        model.addAttribute("refundGuide", subscriptionRepository.findByUser_Id(principal.getUserId())
            .filter(Subscription::canUsePlus)
            .flatMap(found -> paymentRecordService.findRefundGuide(found.getId(), LocalDateTime.now(SEOUL)))
            .orElse(null));
        return "subscription/manage";
    }
}
