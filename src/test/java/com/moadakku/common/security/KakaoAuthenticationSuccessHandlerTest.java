package com.moadakku.common.security;

import com.moadakku.user.dto.KakaoSignupRequestDto;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.KakaoAuthService;
import com.moadakku.user.service.KakaoLinkService;
import com.moadakku.user.service.KakaoSignupService;
import jakarta.validation.Validation;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.util.ReflectionTestUtils;

import static com.moadakku.common.security.KakaoAuthenticationSuccessHandler.*;
import static com.moadakku.user.service.KakaoAuthService.LoginState.SIGNUP_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class KakaoAuthenticationSuccessHandlerTest {

    private static final String EMAIL = "signup@example.com";
    private static final String NICKNAME = "다꾸러";
    private final KakaoAuthService authService = mock(KakaoAuthService.class);
    private final KakaoSignupService signupService = mock(KakaoSignupService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final PersistentLoginTokenService loginTokens = mock(PersistentLoginTokenService.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void signsUpAndLogsInWithCompleteKakaoProfile() {
        User user = new User(null, null, EMAIL, NICKNAME, SignupType.KAKAO);
        ReflectionTestUtils.setField(user, "id", 1);
        when(signupService.register(new KakaoSignupRequestDto(NICKNAME, EMAIL, null), "123", EMAIL))
            .thenReturn(user);

        callback(true, Map.of("nickname", NICKNAME));

        assertThat(response.getHeader("Location")).isEqualTo("/");
        assertThat(request.getSession().getAttribute("SPRING_SECURITY_CONTEXT")).isNotNull();
        assertThat(request.getSession().getAttribute(PENDING_KAKAO_ID)).isNull();
        verify(loginTokens).startLogin(request, response, 1, false);
    }

    @Test
    void asksForNicknameWhenMissing() {
        callback(true, Map.of());

        assertThat(response.getHeader("Location")).isEqualTo("/auth/kakao/signup");
        assertThat(request.getSession().getAttribute(VERIFIED_KAKAO_EMAIL)).isEqualTo(EMAIL);
        assertThat(request.getSession().getAttribute(PENDING_KAKAO_NICKNAME)).isNull();
        verifyNoInteractions(signupService);
    }

    @Test
    void asksForNicknameWhenAlreadyTaken() {
        when(users.existsByNickname(NICKNAME)).thenReturn(true);

        callback(true, Map.of("nickname", NICKNAME));

        assertThat(response.getHeader("Location")).isEqualTo("/auth/kakao/signup");
        assertThat(request.getSession().getAttribute(VERIFIED_KAKAO_EMAIL)).isEqualTo(EMAIL);
        assertThat(request.getSession().getAttribute(PENDING_KAKAO_NICKNAME)).isNull();
        verifyNoInteractions(signupService);
    }

    @Test
    void keepsAvailableNicknameWhenEmailNeedsVerification() {
        callback(false, Map.of("nickname", NICKNAME));

        assertThat(response.getHeader("Location")).isEqualTo("/auth/kakao/signup");
        assertThat(request.getSession().getAttribute(VERIFIED_KAKAO_EMAIL)).isNull();
        assertThat(request.getSession().getAttribute(PENDING_KAKAO_NICKNAME)).isEqualTo(NICKNAME);
        verifyNoInteractions(signupService);
    }

    @Test
    void directsExistingEmailOwnerToLoginAndLink() {
        when(users.existsByEmail(EMAIL)).thenReturn(true);

        callback(true, Map.of("nickname", NICKNAME));

        assertThat(response.getHeader("Location")).isEqualTo("/auth/login?error=kakao_email_exists");
        assertThat(request.getSession(false)).isNull();
        verifyNoInteractions(signupService);
    }

    private void callback(boolean emailVerified, Map<String, String> profile) {
        when(authService.resolveLogin("123")).thenReturn(new KakaoAuthService.LoginResult(SIGNUP_REQUIRED, null));
        var account = Map.of("profile", profile, "email", EMAIL,
            "is_email_valid", true, "is_email_verified", emailVerified);
        var principal = new DefaultOAuth2User(List.of(), Map.of("id", 123L, "kakao_account", account), "id");
        var authentication = new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "kakao");

        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            var handler = new KakaoAuthenticationSuccessHandler(authService, signupService,
                validatorFactory.getValidator(), mock(KakaoLinkService.class), users, loginTokens);
            handler.onAuthenticationSuccess(request, response, authentication);
        }
    }
}
