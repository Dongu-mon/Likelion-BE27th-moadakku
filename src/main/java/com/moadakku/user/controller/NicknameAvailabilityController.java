package com.moadakku.user.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.user.dto.NicknameAvailabilityResponse;
import com.moadakku.user.service.NicknameAvailabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
            @RequestParam("nickname") String nickname,
            @AuthenticationPrincipal UserPrincipal principal) {

        // 프로필 수정에서는 지금 쓰는 내 닉네임을 중복으로 보지 않는다
        if (principal != null) {
            return nicknameAvailabilityService.checkAvailability(nickname, principal.getUserId());
        }

        return nicknameAvailabilityService.checkAvailability(nickname);
    }
}