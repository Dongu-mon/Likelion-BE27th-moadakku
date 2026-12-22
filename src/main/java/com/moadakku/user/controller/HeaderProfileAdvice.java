package com.moadakku.user.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.user.dto.HeaderProfileResponse;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.thymeleaf.context.LazyContextVariable;

// 공통 헤더에 내 닉네임과 사진을 보여주기 위해 모든 화면에 넘긴다
@ControllerAdvice
@RequiredArgsConstructor
public class HeaderProfileAdvice {

    private final UserRepository userRepository;

    // 헤더가 실제로 이 값을 읽을 때만 DB를 조회한다. 화면이 없는 API 요청에서는 조회하지 않는다
    @ModelAttribute("headerProfile")
    public LazyContextVariable<HeaderProfileResponse> headerProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return new LazyContextVariable<>() {
            @Override
            protected HeaderProfileResponse loadValue() {
                if (principal == null) {
                    return null;
                }
                return userRepository.findById(principal.getUserId())
                    .map(HeaderProfileResponse::from)
                    .orElse(null);
            }
        };
    }
}
