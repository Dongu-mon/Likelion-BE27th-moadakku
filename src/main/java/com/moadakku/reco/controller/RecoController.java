package com.moadakku.reco.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.reco.config.RecoProperties;
import com.moadakku.reco.dto.RecoEligibilityDto;
import com.moadakku.reco.dto.RecoItemDto;
import com.moadakku.reco.dto.RecoResultDto;
import com.moadakku.reco.service.RecoService;
import com.moadakku.user.service.PreferenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// 조합 추천 화면 (HTML). 추천 실행은 JSON API(POST /api/me/recommendations/combinations)를 reco.js가 부른다
//   GET /recommend                 기준 문구 선택 (검색·종류·색상·테마로 걸러 볼 수 있다)
//   GET /recommend?session=번호     저장된 추천 결과 (오늘의 문구 조합)
@Controller
@RequiredArgsConstructor
public class RecoController {

    private final RecoService recoService;
    private final PreferenceService preferenceService;
    private final RecoProperties recoProperties;

    @GetMapping("/recommend")
    public String recommend(@AuthenticationPrincipal UserPrincipal user,
                            @RequestParam(required = false) Integer session,
                            @RequestParam(defaultValue = "") String keyword,
                            @RequestParam(required = false) ProductCategory category,
                            @RequestParam(required = false) Integer colorId,
                            @RequestParam(required = false) Integer themeId,
                            Model model) {
        Integer userId = user.getUserId();
        RecoEligibilityDto eligibility = recoService.getEligibility(userId);
        model.addAttribute("eligibility", eligibility);
        model.addAttribute("plus", eligibility.isPlus());

        if (session != null) {
            // 저장된 추천 결과 화면
            model.addAttribute("result", recoService.getResult(userId, session));
            return "reco/recommend";
        }

        // 기준 문구 선택 화면. 추천할 수 없을 때는 안내만 보여 주고, 오늘 받은 조합이 있으면 다시 볼 수 있게 한다
        List<RecoItemDto> bases = eligibility.eligible()
            ? recoService.getBaseCandidates(userId, keyword, category, colorId, themeId) : List.of();
        RecoResultDto today = recoService.getTodayResult(userId);
        model.addAttribute("bases", bases);
        model.addAttribute("needsMoreProducts", eligibility.ownedEligibleCount() < recoProperties.minOwned());
        model.addAttribute("todaySessionId", today == null ? null : today.sessionId());
        model.addAttribute("categories", ProductCategory.values());
        model.addAttribute("options", preferenceService.getOptions());
        return "reco/recommend";
    }
}
