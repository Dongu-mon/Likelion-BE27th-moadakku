package com.moadakku.common.security;

import com.moadakku.user.service.PreferenceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

// 선호 색상·테마를 고르지 않은 카카오 가입 회원이 화면을 열면 프로필 수정 화면으로 보낸다
@RequiredArgsConstructor
public class PreferenceRequiredInterceptor implements HandlerInterceptor {

    // 이미 고른 회원은 화면을 열 때마다 DB를 조회하지 않도록 세션에 회원 ID를 기억한다
    private static final String PREFERENCE_CHECKED_USER_ID = "PREFERENCE_CHECKED_USER_ID";

    private final ObjectProvider<PreferenceService> preferenceService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!isPageRequest(request)
                || authentication == null
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return true;
        }

        HttpSession session = request.getSession();
        if (principal.getUserId().equals(session.getAttribute(PREFERENCE_CHECKED_USER_ID))) {
            return true;
        }

        if (preferenceService.getObject().isSelectionRequired(principal.getUserId())) {
            response.sendRedirect(request.getContextPath() + "/users/me/preferences");
            return false;
        }

        session.setAttribute(PREFERENCE_CHECKED_USER_ID, principal.getUserId());
        return true;
    }

    // 이미지나 API 요청은 막지 않고, 브라우저가 화면을 여는 요청만 확인한다
    private boolean isPageRequest(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return "GET".equals(request.getMethod()) && accept != null && accept.contains("text/html");
    }
}
