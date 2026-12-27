package com.moadakku.reco.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.reco.dto.RecoEligibilityDto;
import com.moadakku.reco.dto.RecoItemDto;
import com.moadakku.reco.dto.RecoResultDto;
import com.moadakku.reco.service.RecoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// 조합 추천 화면 (HTML). 추천 실행은 JSON API(POST /api/me/recommendations/combinations)를 reco.js가 부른다
//   GET /recommend              기준 문구 고르기 (session을 주면 저장된 추천 결과도 함께 보여 준다)
@Controller
@RequiredArgsConstructor
public class RecoController {

    private final RecoService recoService;

    @GetMapping("/recommend")
    public String recommend(@AuthenticationPrincipal UserPrincipal user,
                            @RequestParam(required = false) Integer session,
                            Model model) {
        Integer userId = user.getUserId();
        RecoEligibilityDto eligibility = recoService.getEligibility(userId);
        // 추천 가능할 때만 기준 문구를 고르게 한다 (보유 부족이나 횟수를 다 쓴 경우에는 안내만 보여 준다)
        List<RecoItemDto> bases = eligibility.eligible() ? recoService.getBaseCandidates(userId) : List.of();

        model.addAttribute("eligibility", eligibility);
        model.addAttribute("bases", bases);
        // session을 주면 그 추천, 안 주면 오늘 마지막으로 받은 추천을 보여 준다 (새로고침·재방문해도 유지)
        RecoResultDto result = session != null ? recoService.getResult(userId, session) : recoService.getTodayResult(userId);
        if (result != null) {
            model.addAttribute("result", result);
        }
        return "reco/recommend";
    }
}
