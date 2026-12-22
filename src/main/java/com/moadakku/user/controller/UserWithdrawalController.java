package com.moadakku.user.controller;

import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.user.service.UserWithdrawalService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

@Controller
@RequiredArgsConstructor
public class UserWithdrawalController {

    private final UserWithdrawalService userWithdrawalService;

    @PostMapping(
        value = "/users/me/withdraw",
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE
    )
    public ResponseEntity<Void> withdraw(
            @RequestParam(
                name = "confirm",
                defaultValue = "false"
            ) boolean confirm,
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal()
                    instanceof UserPrincipal principal)) {

            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN
            );
        }

        if (!confirm) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "회원 탈퇴에 동의해야 합니다."
            );
        }

        // 로그인한 본인의 회원 ID만 사용
        userWithdrawalService.withdraw(
            principal.getUserId()
        );

        // 현재 세션 및 인증정보 무효화
        new SecurityContextLogoutHandler()
            .logout(
                request,
                response,
                authentication
            );

        // 로그인 관련 쿠키 제거
        new CookieClearingLogoutHandler(
            "JSESSIONID",
            PersistentLoginTokenService.COOKIE_NAME
        ).logout(
            request,
            response,
            authentication
        );

        return ResponseEntity
            .status(HttpStatus.SEE_OTHER)
            .location(
                URI.create(
                    request.getContextPath()
                        + "/auth/login"
                )
            )
            .build();
    }
}