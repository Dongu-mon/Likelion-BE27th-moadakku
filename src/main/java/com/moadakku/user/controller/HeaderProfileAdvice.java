package com.moadakku.user.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.user.entity.User;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.thymeleaf.context.LazyContextVariable;

// 공통 헤더에 내 프로필 사진을 보여주기 위해 모든 화면에 사진 주소를 넘긴다
@ControllerAdvice
@RequiredArgsConstructor
public class HeaderProfileAdvice {

    private final UserRepository userRepository;

    // 헤더가 실제로 이 값을 읽을 때만 DB를 조회한다. 화면이 없는 API 요청에서는 조회하지 않는다
    @ModelAttribute("headerProfileImageUrl")
    public LazyContextVariable<String> headerProfileImageUrl(@AuthenticationPrincipal UserPrincipal principal) {
        return new LazyContextVariable<>() {
            @Override
            protected String loadValue() {
                if (principal == null) {
                    return null;
                }
                return userRepository.findById(principal.getUserId())
                    .map(User::getProfileImageUrl)
                    .orElse(null);
            }
        };
    }
}
