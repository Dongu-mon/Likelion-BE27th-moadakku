package com.moadakku.user.controller;

import com.moadakku.common.security.EmailVerificationSecurityConfig;
import com.moadakku.common.security.KakaoAuthenticationFailureHandler;
import com.moadakku.common.security.KakaoAuthenticationSuccessHandler;
import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.KakaoSignupService;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static com.moadakku.common.security.KakaoAuthenticationSuccessHandler.PENDING_KAKAO_EXPIRES_AT;
import static com.moadakku.common.security.KakaoAuthenticationSuccessHandler.PENDING_KAKAO_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({KakaoSignupController.class, LoginController.class})
@Import({EmailVerificationSecurityConfig.class, KakaoSignupService.class})
class KakaoSignupControllerTest {

    private static final String SIGNUP_PATH = "/auth/kakao/signup";
    private static final String EMAIL = "signup@example.com";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private KakaoLinkAccountRepository kakaoLinkAccountRepository;

    @MockitoBean
    private EmailVerificationRepository emailVerificationRepository;

    @MockitoBean
    private PersistentLoginTokenService persistentLoginTokenService;

    @MockitoBean
    private KakaoAuthenticationSuccessHandler successHandler;

    @MockitoBean
    private KakaoAuthenticationFailureHandler failureHandler;

    @Test
    void rendersSignupFormWithKakaoEmailAndCsrf() throws Exception {
        mockMvc.perform(get(SIGNUP_PATH).session(pendingSession(true)))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("action=\"" + SIGNUP_PATH + "\"")))
            .andExpect(content().string(matchesPattern("(?s).*<input(?=[^>]*type=\"hidden\")(?=[^>]*name=\"_csrf\")[^>]*>.*")))
            .andExpect(content().string(containsString("value=\"" + EMAIL + "\"")))
            .andExpect(content().string(not(containsString("name=\"loginId\""))))
            .andExpect(content().string(not(containsString("id=\"btnSendCode\""))));
    }

    @Test
    void submitsSignupAndRedirectsToHome() throws Exception {
        MockHttpSession session = pendingSession(true);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            assertThat(user.getLoginId()).isNull();
            ReflectionTestUtils.setField(user, "id", 1);
            return user;
        });

        mockMvc.perform(post(SIGNUP_PATH).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("nickname", "테스트")
                .param("email", EMAIL))
            .andExpect(status().isSeeOther())
            .andExpect(header().string("Location", "/"));

        verify(kakaoLinkAccountRepository).save(any());
        verifyNoInteractions(emailVerificationRepository);
        assertThat(session.getAttribute(PENDING_KAKAO_ID)).isNull();
        assertThat(session.getAttribute("SPRING_SECURITY_CONTEXT")).isNotNull();
    }

    @Test
    void requestsEmailVerificationWhenKakaoDidNotProvideVerifiedEmail() throws Exception {
        mockMvc.perform(post(SIGNUP_PATH).session(pendingSession(false)).with(csrf())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("nickname", "테스트")
                .param("email", EMAIL))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("이메일 인증이 필요합니다.")))
            .andExpect(content().string(containsString("value=\"테스트\"")));
    }

    @Test
    void acceptsVerifiedEmailFromFallbackForm() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        var verification = new EmailVerification(EMAIL, "test-code", now.plusMinutes(5), VerificationPurpose.SIGNUP);
        ReflectionTestUtils.setField(verification, "id", 7);
        ReflectionTestUtils.setField(verification, "verifiedAt", now);
        when(emailVerificationRepository.findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                EMAIL, VerificationPurpose.SIGNUP)).thenReturn(Optional.of(verification));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 1);
            return user;
        });

        mockMvc.perform(post(SIGNUP_PATH).session(pendingSession(false)).with(csrf())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("nickname", "테스트")
                .param("email", EMAIL)
                .param("verificationId", "7"))
            .andExpect(status().isSeeOther())
            .andExpect(header().string("Location", "/"));

        assertThat(verification.isUsed()).isTrue();
        verify(kakaoLinkAccountRepository).save(any());
    }

    @Test
    void rejectsSignupWithoutCsrf() throws Exception {
        mockMvc.perform(post(SIGNUP_PATH).session(pendingSession(true))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("nickname", "테스트")
                .param("email", EMAIL))
            .andExpect(status().isForbidden());

        verifyNoInteractions(kakaoLinkAccountRepository);
    }

    @Test
    void rendersEmailVerificationOnlyWhenThereIsNoVerifiedEmail() throws Exception {
        mockMvc.perform(get(SIGNUP_PATH).session(pendingSession(false)))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("id=\"btnSendCode\"")));
    }

    @Test
    void tellsExistingEmailOwnerToLogInAndLinkKakao() throws Exception {
        mockMvc.perform(get("/auth/login").param("error", "kakao_email_exists"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("마이페이지에서 카카오 계정을 연결해 주세요.")));
    }

    private MockHttpSession pendingSession(boolean verifiedEmail) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PENDING_KAKAO_ID, "kakao-test-id");
        session.setAttribute(PENDING_KAKAO_EXPIRES_AT, System.currentTimeMillis() + 60_000L);
        if (verifiedEmail) {
            session.setAttribute("VERIFIED_KAKAO_EMAIL", EMAIL);
        }
        return session;
    }
}
