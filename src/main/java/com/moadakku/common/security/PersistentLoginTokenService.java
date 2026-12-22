package com.moadakku.common.security;

import com.moadakku.user.entity.PersistentLoginToken;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.PersistentLoginTokenRepository;
import com.moadakku.user.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class PersistentLoginTokenService {

    public static final String COOKIE_NAME = "persistent_login";
    public static final String SESSION_TOKEN_HASH = "USER_PERSISTENT_LOGIN_TOKEN_HASH";
    private static final Duration VALIDITY = Duration.ofDays(14);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PersistentLoginTokenRepository tokenRepository;
    private final UserRepository userRepository;

    // 일반 로그인에서 유지 옵션을 선택한 경우에만 영속 토큰 발급
    @Transactional
    public void startLogin(
            HttpServletRequest request,
            HttpServletResponse response,
            Integer userId,
            boolean persistentLogin) {

        // 같은 브라우저에 남아 있는 이전 자동 로그인 토큰을 폐기
        revokeCurrentTokens(request);
        LoginSessionPolicy.apply(request);

        if (!persistentLogin) {
            writeCookie(request, response, "", Duration.ZERO);
            return;
        }

        // 탈퇴와 토큰 발급이 동시에 발생하지 않도록 동일 회원 행 잠금
        User user = userRepository.findByIdForUpdate(userId)
            .filter(account -> account.getStatus() == UserStatus.ACTIVE)
            .orElseThrow(() -> new DisabledException("로그인할 수 없는 회원입니다."));

        LocalDateTime now = LocalDateTime.now();
        tokenRepository.deleteExpiredByUserId(userId, now);

        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String rawToken = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(random);
        String hash = hash(rawToken);

        // DB에는 원본 토큰이 아닌 SHA-256 해시와 고정 만료 시각만 저장
        tokenRepository.saveAndFlush(
            new PersistentLoginToken(user, hash, now.plusDays(14))
        );

        request.getSession(true).setAttribute(SESSION_TOKEN_HASH, hash);
        writeCookie(request, response, rawToken, VALIDITY);
    }

    // 세션이 없는 요청은 유효한 영속 토큰으로 로그인 복원
    @Transactional(readOnly = true)
    public UserPrincipal restore(
            HttpServletRequest request,
            HttpServletResponse response) {

        String rawToken = readCookie(request);
        if (rawToken == null) {
            return null;
        }

        String hash = hash(rawToken);
        PersistentLoginToken token = tokenRepository.findByTokenHash(hash)
            .orElse(null);

        if (token == null
                || !LocalDateTime.now().isBefore(token.getExpiresAt())
                || token.getUser().getStatus() != UserStatus.ACTIVE) {
            writeCookie(request, response, "", Duration.ZERO);
            return null;
        }

        UserPrincipal principal = new UserPrincipal(token.getUser());
        principal.eraseCredentials();

        // 자동 로그인도 새로운 세션 ID를 사용하되 토큰 만료일은 갱신하지 않음
        request.getSession(true);
        request.changeSessionId();
        LoginSessionPolicy.apply(request);
        request.getSession(true).setAttribute(SESSION_TOKEN_HASH, hash);

        return principal;
    }

    @Transactional(readOnly = true)
    public boolean isSessionTokenValid(HttpSession session, Integer userId) {
        if (session == null) {
            return false;
        }
        Object hash = session.getAttribute(SESSION_TOKEN_HASH);
        return hash == null || (hash instanceof String value
            && tokenRepository.existsByTokenHashAndUser_IdAndExpiresAtAfter(
                value, userId, LocalDateTime.now()
            ));
    }

    // 로그아웃: 현재 브라우저의 토큰만 폐기
    @Transactional
    public void revokeCurrent(HttpServletRequest request, HttpServletResponse response) {
        revokeCurrentTokens(request);
        writeCookie(request, response, "", Duration.ZERO);
    }

    // 회원 탈퇴 및 비밀번호 재설정에서 호출
    @Transactional
    public void revokeAll(Integer userId) {
        tokenRepository.deleteAllByUserId(userId);
    }

    private void revokeCurrentTokens(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String sessionHash = null;
        if (session != null) {
            Object value = session.getAttribute(SESSION_TOKEN_HASH);
            if (value instanceof String hash) {
                sessionHash = hash;
                tokenRepository.deleteByTokenHash(hash);
            }
            session.removeAttribute(SESSION_TOKEN_HASH);
        }

        String rawToken = readCookie(request);
        if (rawToken != null) {
            String cookieHash = hash(rawToken);
            if (!cookieHash.equals(sessionHash)) {
                tokenRepository.deleteByTokenHash(cookieHash);
            }
        }
    }

    private String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())
                    && cookie.getValue() != null
                    && cookie.getValue().matches("[A-Za-z0-9_-]{43}")) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void writeCookie(
            HttpServletRequest request,
            HttpServletResponse response,
            String value,
            Duration maxAge) {

        String contextPath = request.getContextPath();
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(request.isSecure())
            .sameSite("Lax")
            .path(contextPath.isEmpty() ? "/" : contextPath)
            .maxAge(maxAge)
            .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String hash(String rawToken) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.US_ASCII))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", exception);
        }
    }
}
