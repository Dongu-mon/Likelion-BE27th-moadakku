package com.moadakku.product.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.dto.SleepSettingDto;
import com.moadakku.product.service.SleepProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 잠자는 문구 추천 설정 API
@RestController
@RequestMapping("/api/me/idle-recommendation-settings")
@RequiredArgsConstructor
public class SleepSettingController {

    private final SleepProductService sleepProductService;

    @GetMapping
    public SleepSettingDto getSetting(@AuthenticationPrincipal UserPrincipal user) {
        return sleepProductService.getSetting(user.getUserId());
    }

    @PutMapping
    public SleepSettingDto updateSetting(@AuthenticationPrincipal UserPrincipal user,
                                         @Valid @RequestBody SleepSettingDto request) {
        return sleepProductService.updateSetting(user.getUserId(), request);
    }
}
