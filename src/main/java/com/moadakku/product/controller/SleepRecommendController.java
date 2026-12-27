package com.moadakku.product.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.reco.dto.WeeklySleepDto;
import com.moadakku.reco.service.SleepWeeklyService;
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

    @GetMapping("/recommend/sleep")
    public String weekly(@AuthenticationPrincipal UserPrincipal user, Model model) {
        WeeklySleepDto weekly = sleepWeeklyService.getWeekly(user.getUserId(), LocalDate.now());

        model.addAttribute("cards", weekly.cards());
        model.addAttribute("moreCount", weekly.moreCount());
        model.addAttribute("inactiveDays", weekly.setting().inactiveDays());
        model.addAttribute("weekdayLabel", weekly.setting().weekday().getDisplayName(TextStyle.FULL, Locale.KOREAN));
        return "product/sleep-weekly";
    }
}
