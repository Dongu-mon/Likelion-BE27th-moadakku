package com.moadakku.common.security;

import jakarta.servlet.http.HttpServletRequest;

import java.time.Duration;

public final class LoginSessionPolicy {

    private LoginSessionPolicy() {
    }

    public static void apply(HttpServletRequest request) {
        // 로그인 유지 여부와 관계없이 서버 세션 자체는 30분 유휴 만료
        request.getSession(true).setMaxInactiveInterval(
            (int) Duration.ofMinutes(30).toSeconds()
        );
        MemberSessionValidationFilter.recordAuthentication(request);
    }
}
