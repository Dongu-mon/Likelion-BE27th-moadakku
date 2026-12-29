package com.moadakku.product.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.reco.dto.WeeklySleepDto;
import com.moadakku.product.service.SleepProductService;
import com.moadakku.reco.service.RecoPolicy;
import com.moadakku.reco.service.SleepWeeklyService;
import com.moadakku.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

// 이번 주 잠자는 문구 추천 화면 (설정 화면은 ProductController의 /recommend/sleep-setting)
@Controller
@RequiredArgsConstructor
public class SleepRecommendController {

    private final SleepWeeklyService sleepWeeklyService;
    private final SleepProductService sleepProductService;
    private final RecoPolicy recoPolicy;
    private final SubscriptionService subscriptionService;

    @GetMapping("/recommend/sleep")
    public String weekly(@AuthenticationPrincipal UserPrincipal user, Model model) {
        Integer userId = user.getUserId();
        // 주간 추천은 플러스 회원 기능이다 (weekly-plus-only=true일 때). 아니면 안내만 보여 준다
        boolean locked = !recoPolicy.canUseWeekly(userId);
        WeeklySleepDto weekly = locked
            ? new WeeklySleepDto(sleepProductService.getSetting(userId), java.util.List.of(), 0)
            : sleepWeeklyService.getWeekly(userId, LocalDate.now());
        model.addAttribute("locked", locked);
        if (!locked) {
            subscriptionService.recordPlusUse(userId);   // 주간 추천 조회는 플러스 기능 사용 (FUNC-SUB-026)
        }

        model.addAttribute("cards", weekly.cards());
        model.addAttribute("moreCount", weekly.moreCount());
        model.addAttribute("inactiveDays", weekly.setting().inactiveDays());
        model.addAttribute("weekdayLabel", weekly.setting().weekday().getDisplayName(TextStyle.FULL, Locale.KOREAN));
        return "product/sleep-weekly";
    }
}
