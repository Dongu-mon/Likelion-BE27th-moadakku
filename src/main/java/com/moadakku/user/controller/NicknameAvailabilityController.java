package com.moadakku.user.controller;

import com.moadakku.user.dto.NicknameAvailabilityResponse;
import com.moadakku.user.service.NicknameAvailabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/nicknames")
public class NicknameAvailabilityController {

    private final NicknameAvailabilityService nicknameAvailabilityService;

    // 닉네임 중복 확인
    @GetMapping("/availability")
    public NicknameAvailabilityResponse checkAvailability(
            @RequestParam("nickname") String nickname) {

        return nicknameAvailabilityService.checkAvailability(nickname);
    }
}