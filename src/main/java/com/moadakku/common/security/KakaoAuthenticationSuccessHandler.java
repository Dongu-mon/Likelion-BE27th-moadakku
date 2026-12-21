package com.moadakku.common.security;

import com.moadakku.user.controller.KakaoLinkController;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.KakaoAuthService;
import com.moadakku.user.service.KakaoLinkService;
import com.moadakku.user.exception.SignupException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class KakaoAuthenticationSuccessHandler
        implements AuthenticationSuccessHandler {

    public static final String PENDING_KAKAO_ID =
        "PENDING_KAKAO_ID";

    public static final String PENDING_KAKAO_EXPIRES_AT =
        "PENDING_KAKAO_EXPIRES_AT";

    public static final String VERIFIED_KAKAO_EMAIL =
        "VERIFIED_KAKAO_EMAIL";

    private final KakaoAuthService kakaoAuthService;
    private final KakaoLinkService kakaoLinkService;
    private final UserRepository userRepository;
    private final PersistentLoginTokenService persistentLoginTokenService;

    private final HttpSessionSecurityContextRepository
        contextRepository =
            new HttpSessionSecurityContextRepository();

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) {

        clearAuthentication(request, response);

        HttpSession session = request.getSession(false);

        Object linkUserId = session == null ? null :
            session.getAttribute(
                KakaoLinkController.LINK_USER_ID
            );

        Object linkExpiry = session == null ? null :
            session.getAttribute(
                KakaoLinkController.LINK_EXPIRES_AT
            );

        Object linkState = session == null ? null :
            session.getAttribute(
                KakaoAuthorizationRequestResolver.LINK_STATE
            );

        KakaoAuthorizationRequestResolver
            .clearLinkSession(session);

        clearPendingSignup(session);

        if (!(authentication.getPrincipal()
                instanceof OAuth2User oauthUser)) {

            redirect(request, response, "/auth/login?error");
            return;
        }

        Object kakaoId = oauthUser.getAttribute("id");

        if (kakaoId == null) {
            redirect(request, response, "/auth/login?error");
            return;
        }

        String socialUserId = kakaoId.toString();

        // 기존 회원의 카카오 계정 연결
        if (linkUserId != null || linkState != null) {

            if (!(linkUserId instanceof Integer userId)
                    || !(linkExpiry instanceof Long expiry)
                    || System.currentTimeMillis() >= expiry
                    || !hasValidMemberSession(session, userId)
                    || !(linkState instanceof String state)
                    || !Objects.equals(
                        state, request.getParameter("state")
                    )) {

                redirect(
                    request, response,
                    "/auth/login?error=kakao_link"
                );
                return;
            }

            handleLink(
                request, response, userId, socialUserId
            );

            return;
        }

        // 일반 카카오 로그인
        KakaoAuthService.LoginResult result;

        try {
            result = kakaoAuthService.resolveLogin(
                socialUserId
            );

        } catch (OAuth2AuthenticationException exception) {

            redirect(request, response, "/auth/login?error");
            return;
        }

        switch (result.state()) {

            case EXISTING_MEMBER -> {

                User user = findActiveUser(result.userId());

                if (user == null) {
                    redirect(
                        request, response, "/auth/login?error"
                    );
                    return;
                }

                authenticateMember(request, response, user);

                persistentLoginTokenService.startLogin(request, response, user.getId(), false);

                redirect(request, response, "/");
            }

            case SIGNUP_REQUIRED -> {

                persistentLoginTokenService.revokeCurrent(request, response);

                HttpSession pendingSession =
                    request.getSession(true);

                request.changeSessionId();

                pendingSession.setAttribute(
                    PENDING_KAKAO_ID,
                    socialUserId
                );

                pendingSession.setAttribute(
                    PENDING_KAKAO_EXPIRES_AT,
                    System.currentTimeMillis() + 600_000L
                );

                String verifiedEmail =
                    extractVerifiedEmail(oauthUser);

                if (verifiedEmail != null) {

                    pendingSession.setAttribute(
                        VERIFIED_KAKAO_EMAIL,
                        verifiedEmail
                    );
                }

                redirect(
                    request, response, "/auth/kakao/signup"
                );
            }

            case UNLINKED_ACCOUNT -> redirect(
                request, response,
                "/auth/login?error=kakao_unlinked"
            );
        }
    }

    // 계정 연결 시 기존 로그인 유효기간 검증
    private boolean hasValidMemberSession(HttpSession session, Integer userId) {

        if (session == null) {
            return false;
        }

        Object authenticatedAt = session.getAttribute(
            MemberSessionValidationFilter.AUTHENTICATED_AT
        );

        long now = System.currentTimeMillis();

        return authenticatedAt instanceof Long issuedAt
            && issuedAt <= now
            && now - issuedAt
                < java.time.Duration.ofDays(14).toMillis()
            && persistentLoginTokenService.isSessionTokenValid(session, userId);
    }

    private void handleLink(
            HttpServletRequest request,
            HttpServletResponse response,
            Integer userId,
            String socialUserId) {

        User user = findActiveUser(userId);

        if (user == null) {
            redirect(request, response, "/auth/login?error");
            return;
        }

        try {
            kakaoLinkService.link(userId, socialUserId);

        } catch (org.springframework.dao.DataIntegrityViolationException exception) {

            if (!com.moadakku.user.exception.KakaoDuplicateConflict.matches(exception)) {
                throw exception;
            }

            authenticateMember(request, response, user);

            redirect(
                request, response,
                "/members/me?error=kakao_link"
            );

            return;

        } catch (SignupException exception) {

            authenticateMember(request, response, user);

            redirect(
                request, response,
                "/members/me?error=kakao_link"
            );

            return;
        }

        authenticateMember(request, response, user);

        redirect(
            request, response,
            "/members/me?kakao=linked"
        );
    }

    private String extractVerifiedEmail(OAuth2User oauthUser) {

        Object account =
            oauthUser.getAttribute("kakao_account");

        if (!(account instanceof Map<?, ?> attributes)) {
            return null;
        }

        if (!Boolean.TRUE.equals(
                attributes.get("is_email_valid"))
                || !Boolean.TRUE.equals(
                    attributes.get("is_email_verified"))) {

            return null;
        }

        Object email = attributes.get("email");

        return email instanceof String value
            && !value.isBlank()
            && value.length() <= 100
                ? value : null;
    }

    private User findActiveUser(Integer userId) {

        return userRepository.findById(userId)
            .filter(user ->
                user.getStatus() == UserStatus.ACTIVE
            )
            .orElse(null);
    }

    private void authenticateMember(
            HttpServletRequest request,
            HttpServletResponse response,
            User user) {

        MemberPrincipal principal =
            new MemberPrincipal(user);

        principal.eraseCredentials();

        Authentication authentication =
            UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities()
            );

        request.getSession(true);
        request.changeSessionId();

        var context =
            SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);

        SecurityContextHolder.setContext(context);

        contextRepository.saveContext(
            context, request, response
        );
    }

    private void clearAuthentication(
            HttpServletRequest request,
            HttpServletResponse response) {

        SecurityContextHolder.clearContext();

        contextRepository.saveContext(
            SecurityContextHolder.createEmptyContext(),
            request,
            response
        );
    }

    private void clearPendingSignup(HttpSession session) {

        if (session == null) {
            return;
        }

        session.removeAttribute(PENDING_KAKAO_ID);
        session.removeAttribute(PENDING_KAKAO_EXPIRES_AT);
        session.removeAttribute(VERIFIED_KAKAO_EMAIL);
    }

    private void redirect(
            HttpServletRequest request,
            HttpServletResponse response,
            String path) {

        response.setStatus(HttpServletResponse.SC_FOUND);

        response.setHeader(
            "Location",
            request.getContextPath() + path
        );
    }
}