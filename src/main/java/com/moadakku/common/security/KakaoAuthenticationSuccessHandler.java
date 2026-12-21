package com.moadakku.common.security;

import com.moadakku.user.controller.KakaoLinkController;
import com.moadakku.user.dto.KakaoSignupRequestDto;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.KakaoAuthService;
import com.moadakku.user.service.KakaoLinkService;
import com.moadakku.user.exception.KakaoDuplicateConflict;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.service.KakaoSignupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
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

    public static final String PENDING_KAKAO_NICKNAME = "PENDING_KAKAO_NICKNAME";

    private final KakaoAuthService kakaoAuthService;
    private final KakaoSignupService kakaoSignupService;
    private final Validator validator;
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

            case SIGNUP_REQUIRED -> handleSignup(request, response, oauthUser, socialUserId);

            case UNLINKED_ACCOUNT -> redirect(
                request, response,
                "/auth/login?error=kakao_unlinked"
            );
        }
    }

    private void handleSignup(
            HttpServletRequest request,
            HttpServletResponse response,
            OAuth2User oauthUser,
            String socialUserId) {

        persistentLoginTokenService.revokeCurrent(request, response);

        String email = extractVerifiedEmail(oauthUser);
        if (email != null && userRepository.existsByEmail(email)) {
            redirect(request, response, "/auth/login?error=kakao_email_exists");
            return;
        }

        String nickname = extractNickname(oauthUser);
        var form = new KakaoSignupRequestDto(nickname, email, null);
        boolean usableNickname = validator.validateProperty(form, "nickname").isEmpty()
            && !userRepository.existsByNickname(form.nickname());

        if (email != null && usableNickname && validator.validate(form).isEmpty()) {
            try {
                User user = kakaoSignupService.register(form, socialUserId, email);
                authenticateMember(request, response, user);
                persistentLoginTokenService.startLogin(request, response, user.getId(), false);
                redirect(request, response, "/");
                return;
            } catch (SignupException exception) {
                if (exception.getReason() != SignupException.Reason.CONFLICT) {
                    throw exception;
                }
            } catch (DataIntegrityViolationException exception) {
                if (!KakaoDuplicateConflict.matches(exception)) {
                    throw exception;
                }
            }

            // 다른 가입 요청이 먼저 이메일이나 닉네임을 사용했을 수 있습니다.
            if (userRepository.existsByEmail(email)) {
                redirect(request, response, "/auth/login?error=kakao_email_exists");
                return;
            }
            usableNickname = !userRepository.existsByNickname(form.nickname());
        }

        HttpSession pendingSession = request.getSession(true);
        request.changeSessionId();
        pendingSession.setAttribute(PENDING_KAKAO_ID, socialUserId);
        pendingSession.setAttribute(PENDING_KAKAO_EXPIRES_AT, System.currentTimeMillis() + 600_000L);
        pendingSession.setAttribute(VERIFIED_KAKAO_EMAIL, email);
        pendingSession.setAttribute(PENDING_KAKAO_NICKNAME, usableNickname ? form.nickname() : null);
        redirect(request, response, "/auth/kakao/signup");
    }

    private String extractNickname(OAuth2User oauthUser) {
        if (oauthUser.getAttribute("kakao_account") instanceof Map<?, ?> account
                && account.get("profile") instanceof Map<?, ?> profile
                && profile.get("nickname") instanceof String nickname) {
            return nickname;
        }
        return null;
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
            && validator.validateValue(KakaoSignupRequestDto.class, "email", value).isEmpty()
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
        session.removeAttribute(PENDING_KAKAO_NICKNAME);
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