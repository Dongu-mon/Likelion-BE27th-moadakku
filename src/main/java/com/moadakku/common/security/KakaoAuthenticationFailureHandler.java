package com.moadakku.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class KakaoAuthenticationFailureHandler
        implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) {

        HttpSession session = request.getSession(false);

        KakaoAuthorizationRequestResolver
            .clearLinkSession(session);

        if (session != null) {

            session.removeAttribute(
                KakaoAuthenticationSuccessHandler.PENDING_KAKAO_ID
            );

            session.removeAttribute(
                KakaoAuthenticationSuccessHandler.PENDING_KAKAO_EXPIRES_AT
            );

            session.removeAttribute(
                KakaoAuthenticationSuccessHandler.VERIFIED_KAKAO_EMAIL
            );
        }

        response.setStatus(HttpServletResponse.SC_FOUND);

        response.setHeader(
            "Location",
            request.getContextPath()
                + "/auth/login?error=kakao"
        );
    }
}