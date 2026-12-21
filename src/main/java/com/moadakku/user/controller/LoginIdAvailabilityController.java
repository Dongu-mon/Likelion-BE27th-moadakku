package com.moadakku.user.controller;

import com.moadakku.user.dto.LoginIdAvailabilityResponse;
import com.moadakku.user.service.LoginIdAvailabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/login-ids")
public class LoginIdAvailabilityController {

    private final LoginIdAvailabilityService loginIdAvailabilityService;

    // 아이디 중복 확인
    @GetMapping("/availability")
    public LoginIdAvailabilityResponse checkAvailability(
            @RequestParam("loginId") String loginId) {

        return loginIdAvailabilityService.checkAvailability(loginId);
    }
}
