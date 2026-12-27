package com.moadakku.payment.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.payment.service.PaymentRecordService;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.subscription.repository.SubscriptionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

// 구독 화면
@Controller
public class PlusViewController {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRecordService paymentRecordService;
    private final String tossClientKey;

    public PlusViewController(SubscriptionRepository subscriptionRepository,
                              PaymentRecordService paymentRecordService,
                              @Value("${app.payment.client-key}") String tossClientKey) {
        this.subscriptionRepository = subscriptionRepository;
        this.paymentRecordService = paymentRecordService;
        this.tossClientKey = tossClientKey;
    }


    @GetMapping({"/plus", "/plus/success", "/plus/fail"})
    public String plus(@AuthenticationPrincipal UserPrincipal user, Model model) {
        Optional<Subscription> subscription = subscriptionRepository.findByUser_Id(user.getUserId());

        model.addAttribute("subscribed", subscription.map(Subscription::canUsePlus).orElse(false));

        model.addAttribute("graceLastDate", subscription.map(this::findGraceLastDate).orElse(null));
        model.addAttribute("refundGuide", subscription.filter(Subscription::canUsePlus)
            .flatMap(found -> paymentRecordService.findRefundGuide(found.getId(), LocalDateTime.now(SEOUL)))
            .orElse(null));
        model.addAttribute("price", PaymentRecordService.PLUS_PRICE);
        model.addAttribute("tossClientKey", tossClientKey);

        model.addAttribute("customerKey", UUID.randomUUID().toString());
        return "payment/plus";
    }

    // 유예는 4일째 0시에 끝나므로 그 전날이 결제할 수 있는 마지막 날
    private LocalDate findGraceLastDate(Subscription subscription) {
        boolean inGrace = subscription.getStatus() == SubscriptionStatus.GRACE
            && subscription.getGraceEndAt().isAfter(LocalDateTime.now(SEOUL));
        return inGrace ? subscription.getGraceEndAt().toLocalDate().minusDays(1) : null;
    }
}
