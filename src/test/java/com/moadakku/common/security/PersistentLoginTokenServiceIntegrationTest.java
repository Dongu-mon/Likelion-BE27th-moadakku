package com.moadakku.common.security;

import com.moadakku.user.entity.PersistentLoginToken;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.PersistentLoginTokenRepository;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.UserWithdrawalService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class PersistentLoginTokenServiceIntegrationTest {

    @Autowired
    private PersistentLoginTokenService persistentLoginTokenService;

    @Autowired
    private PersistentLoginTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserWithdrawalService withdrawalService;

    @Test
    void normalLoginUsesThirtyMinuteSessionWithoutPersistentToken() {
        User user = createUser();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        persistentLoginTokenService.startLogin(request, response, user.getId(), false);

        assertThat(request.getSession().getMaxInactiveInterval()).isEqualTo(1800);
        assertThat(response.getHeader("Set-Cookie")).contains("Max-Age=0");
        assertThat(request.getSession().getAttribute(PersistentLoginTokenService.SESSION_TOKEN_HASH))
            .isNull();
    }

    @Test
    void issuedTokenIsHashedAndRestoredWithoutExtendingExpiry() throws Exception {
        User user = createUser();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.setSecure(true);

        LocalDateTime before = LocalDateTime.now().minusSeconds(1);
        persistentLoginTokenService.startLogin(request, response, user.getId(), true);

        String rawToken = rawToken(response);
        String hash = hash(rawToken);
        PersistentLoginToken saved = tokenRepository.findByTokenHash(hash).orElseThrow();
        LocalDateTime expiresAt = saved.getExpiresAt();

        assertThat(rawToken).hasSize(43).isNotEqualTo(saved.getTokenHash());
        assertThat(expiresAt).isAfter(before.plusDays(14))
            .isBefore(LocalDateTime.now().plusDays(14).plusSeconds(1));
        assertThat(response.getHeader("Set-Cookie"))
            .contains("HttpOnly", "Secure", "SameSite=Lax", "Max-Age=1209600");

        MockHttpServletRequest restored = requestWithToken(rawToken);
        MockHttpServletResponse restoredResponse = new MockHttpServletResponse();

        MemberPrincipal principal = persistentLoginTokenService.restore(restored, restoredResponse);

        assertThat(principal).isNotNull();
        assertThat(principal.getUserId()).isEqualTo(user.getId());
        assertThat(principal.getPassword()).isNull();
        assertThat(restored.getSession().getMaxInactiveInterval()).isEqualTo(1800);
        assertThat(restoredResponse.getHeader("Set-Cookie")).isNull();
        assertThat(tokenRepository.findByTokenHash(hash).orElseThrow().getExpiresAt())
            .isEqualTo(expiresAt);
    }

    @Test
    void expiredTokenCannotRestore() throws Exception {
        User user = createUser();
        String raw = "a".repeat(43);
        tokenRepository.saveAndFlush(new PersistentLoginToken(
            user, hash(raw), LocalDateTime.now().minusSeconds(1)
        ));

        MockHttpServletResponse response = new MockHttpServletResponse();
        assertThat(persistentLoginTokenService.restore(requestWithToken(raw), response)).isNull();
        assertThat(response.getHeader("Set-Cookie")).contains("Max-Age=0");
    }

    @Test
    void logoutRevokesOnlyCurrentDeviceAndWithdrawalRevokesRemainingTokens() {
        User user = createUser();

        MockHttpServletRequest first = new MockHttpServletRequest();
        MockHttpServletResponse firstResponse = new MockHttpServletResponse();
        persistentLoginTokenService.startLogin(first, firstResponse, user.getId(), true);

        MockHttpServletRequest second = new MockHttpServletRequest();
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        persistentLoginTokenService.startLogin(second, secondResponse, user.getId(), true);

        String firstToken = rawToken(firstResponse);
        String secondToken = rawToken(secondResponse);

        persistentLoginTokenService.revokeCurrent(first, new MockHttpServletResponse());

        assertThat(persistentLoginTokenService.restore(
            requestWithToken(firstToken), new MockHttpServletResponse()
        )).isNull();

        assertThat(persistentLoginTokenService.restore(
            requestWithToken(secondToken), new MockHttpServletResponse()
        )).isNotNull();

        withdrawalService.withdraw(user.getId());

        assertThat(persistentLoginTokenService.isSessionTokenValid(second.getSession(), user.getId()))
            .isFalse();
        assertThat(persistentLoginTokenService.restore(
            requestWithToken(secondToken), new MockHttpServletResponse()
        )).isNull();
    }

    private User createUser() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(new User(
            "t" + suffix, "x".repeat(60), suffix + "@example.com",
            "t" + suffix, SignupType.NORMAL
        ));
    }

    private String rawToken(MockHttpServletResponse response) {
        String header = response.getHeader("Set-Cookie");
        assertThat(header).startsWith(PersistentLoginTokenService.COOKIE_NAME + "=");
        return header.substring(header.indexOf('=') + 1, header.indexOf(';'));
    }

    private MockHttpServletRequest requestWithToken(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(PersistentLoginTokenService.COOKIE_NAME, token));
        return request;
    }

    private String hash(String raw) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(raw.getBytes(StandardCharsets.US_ASCII)));
    }
}
