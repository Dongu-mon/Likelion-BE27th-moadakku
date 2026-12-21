package com.moadakku.user.controller;

import com.moadakku.user.entity.User;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.KakaoLinkService;
import com.moadakku.user.exception.SignupException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

@Controller
@RequiredArgsConstructor
public class KakaoLinkController {

    public static final String LINK_USER_ID =
        "KAKAO_LINK_USER_ID";

    public static final String LINK_EXPIRES_AT =
        "KAKAO_LINK_EXPIRES_AT";

    private final UserRepository userRepository;
    private final KakaoLinkService kakaoLinkService;

    // 카카오 계정 연결 시작
    @GetMapping("/auth/kakao/link")
    public ResponseEntity<Void> startLink(
            Authentication authentication,
            HttpServletRequest request) {

        User user = findCurrentUser(authentication);

        HttpSession session = request.getSession(true);

        session.setAttribute(
            LINK_USER_ID,
            user.getId()
        );

        session.setAttribute(
            LINK_EXPIRES_AT,
            System.currentTimeMillis() + 600_000L
        );

        return ResponseEntity.status(HttpStatus.FOUND)
            .location(URI.create(
                request.getContextPath()
                    + "/oauth2/authorization/kakao"
            ))
            .build();
    }

    // 카카오 계정 연결 해제
    @PostMapping("/members/me/kakao/unlink")
    public ResponseEntity<Void> unlink(
            Authentication authentication,
            HttpServletRequest request) {

        User user = findCurrentUser(authentication);

        try {
            kakaoLinkService.unlink(user.getId());

        } catch (SignupException exception) {

            HttpStatus status =
                exception.getReason()
                    == SignupException.Reason.CONFLICT
                    ? HttpStatus.CONFLICT
                    : HttpStatus.BAD_REQUEST;

            throw new ResponseStatusException(
                status,
                exception.getMessage()
            );
        }

        return ResponseEntity.status(HttpStatus.SEE_OTHER)
            .location(URI.create(
                request.getContextPath() + "/members/me"
            ))
            .build();
    }

    private User findCurrentUser(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED
            );
        }

        if (!(authentication.getPrincipal() instanceof
                com.moadakku.common.security.MemberPrincipal principal)) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED
            );
        }

        return userRepository.findById(principal.getUserId())
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED
                )
            );
    }
}