package com.moadakku.common.security;

import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@RequiredArgsConstructor
public class MemberSessionValidationFilter
        extends OncePerRequestFilter {

    public static final String AUTHENTICATED_AT =
        "MEMBER_AUTHENTICATED_AT";

    private static final long MAX_SESSION_AGE =
        Duration.ofDays(14).toMillis();

    private final UserRepository userRepository;
    private final PersistentLoginTokenService persistentLoginTokenService;
    private final HttpSessionSecurityContextRepository contextRepository =
        new HttpSessionSecurityContextRepository();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        var authentication =
            SecurityContextHolder.getContext()
                .getAuthentication();

        // 기존 세션이 없을 때만 DB 토큰으로 인증을 복원
        HttpSession previousSession = request.getSession(false);
        boolean pendingKakaoSignup = previousSession != null
            && previousSession.getAttribute(
                KakaoAuthenticationSuccessHandler.PENDING_KAKAO_ID
            ) != null;

        if (!pendingKakaoSignup && (authentication == null
                || authentication instanceof AnonymousAuthenticationToken)) {

            MemberPrincipal restored = persistentLoginTokenService.restore(request, response);
            if (restored != null) {
                authentication = UsernamePasswordAuthenticationToken.authenticated(
                    restored, null, restored.getAuthorities()
                );
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
                contextRepository.saveContext(context, request, response);
            }
        }

        if (authentication == null
                || !(authentication.getPrincipal()
                    instanceof MemberPrincipal principal)) {

            filterChain.doFilter(request, response);
            return;
        }

        HttpSession session = request.getSession(false);

        Object authenticatedAt = session == null
            ? null
            : session.getAttribute(AUTHENTICATED_AT);

        boolean expired =
            !(authenticatedAt instanceof Long issuedAt)
            || issuedAt > System.currentTimeMillis()
            || System.currentTimeMillis() - issuedAt
                >= MAX_SESSION_AGE;

        boolean active = userRepository
            .findById(principal.getUserId())
            .map(user ->
                user.getStatus() == UserStatus.ACTIVE
            )
            .orElse(false);

        boolean tokenValid = !expired && active
            && persistentLoginTokenService.isSessionTokenValid(session, principal.getUserId());

        if (!tokenValid) {

            persistentLoginTokenService.revokeCurrent(request, response);

            new SecurityContextLogoutHandler()
                .logout(
                    request,
                    response,
                    authentication
                );

            new org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler(
                "JSESSIONID"
            ).logout(request, response, authentication);

            String path = request.getRequestURI().substring(request.getContextPath().length());

            if (path.startsWith("/api/")) {
                response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED
                );
                return;
            }

            response.setStatus(302);

            response.setHeader(
                "Location",
                request.getContextPath() + "/auth/login"
            );

            return;
        }

        filterChain.doFilter(request, response);
    }

    public static void recordAuthentication(
            HttpServletRequest request) {

        request.getSession(true).setAttribute(
            AUTHENTICATED_AT,
            System.currentTimeMillis()
        );
    }
}