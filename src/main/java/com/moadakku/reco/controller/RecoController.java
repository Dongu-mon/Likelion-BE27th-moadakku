package com.moadakku.reco.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.reco.dto.RecoEligibilityDto;
import com.moadakku.reco.dto.RecoItemDto;
import com.moadakku.reco.service.RecoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// 조합 추천 화면
//   GET  /recommend              기준 문구 고르기 (session을 주면 저장된 추천 결과도 함께 보여 준다)
//   POST /recommend              기준 문구로 조합을 추천해 저장하고 결과 화면으로 이동
// 추천은 저장과 횟수에 영향을 주므로 POST로 받고, 결과는 GET으로 다시 볼 수 있게 했다 (새로고침해도 다시 추천되지 않는다)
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
        List<RecoItemDto> bases = eligibility.eligible() ? recoService.getBaseCandidates(userId) : List.of();

        model.addAttribute("eligibility", eligibility);
        model.addAttribute("bases", bases);
        if (session != null) {
            model.addAttribute("result", recoService.getResult(userId, session));
        }
        return "reco/recommend";
    }

    @PostMapping("/recommend")
    public String create(@AuthenticationPrincipal UserPrincipal user, @RequestParam Integer base) {
        Integer sessionId = recoService.createCombination(user.getUserId(), base);
        return "redirect:/recommend?session=" + sessionId;
    }
}
