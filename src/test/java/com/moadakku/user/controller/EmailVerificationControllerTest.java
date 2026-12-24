package com.moadakku.user.controller;

import com.moadakku.common.security.EmailVerificationSecurityConfig;
import com.moadakku.user.dto.EmailVerificationRequest;
import com.moadakku.user.dto.EmailVerificationResponse;
import com.moadakku.user.dto.EmailVerificationConfirmRequest;
import com.moadakku.user.dto.EmailVerificationConfirmResponse;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.enums.EmailVerificationError;
import com.moadakku.user.exception.EmailVerificationException;
import com.moadakku.user.service.EmailVerificationService;
import com.moadakku.common.security.KakaoAuthenticationFailureHandler;
import com.moadakku.common.security.KakaoAuthenticationSuccessHandler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EmailVerificationController.class)
@Import(EmailVerificationSecurityConfig.class)
class EmailVerificationControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.moadakku.common.security.PersistentLoginTokenService persistentLoginTokenService;
    @MockitoBean private KakaoAuthenticationSuccessHandler kakaoAuthenticationSuccessHandler;
    @MockitoBean private KakaoAuthenticationFailureHandler kakaoAuthenticationFailureHandler;


    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.moadakku.user.repository.UserRepository userRepository;


    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmailVerificationService emailVerificationService;

    private static final String SEND_URL =
        "/api/auth/email-verifications";

    private static final String VERIFY_URL =
        "/api/auth/email-verifications/verify";

    @Test
    @DisplayName("비로그인 사용자는 이메일 인증번호를 요청할 수 있다")
    void sendVerificationCodeSuccess() throws Exception {

        // given
        EmailVerificationRequest request =
            new EmailVerificationRequest(
                "test@example.com",
                VerificationPurpose.SIGNUP
            );

        given(emailVerificationService.sendVerificationCode(request))
            .willReturn(new EmailVerificationResponse(1, 300));

        // when & then
        mockMvc.perform(
                post(SEND_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com",
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verificationId").value(1))
            .andExpect(jsonPath("$.expiresIn").value(300));

        verify(emailVerificationService)
            .sendVerificationCode(request);
    }

    @Test
    @DisplayName("비로그인 사용자는 이메일 인증번호를 확인할 수 있다")
    void confirmVerificationCodeSuccess() throws Exception {

        // given
        EmailVerificationConfirmRequest request =
            new EmailVerificationConfirmRequest(
                "test@example.com",
                1,
                "123456",
                VerificationPurpose.SIGNUP
            );

        given(emailVerificationService.confirmVerificationCode(request))
            .willReturn(
                new EmailVerificationConfirmResponse(true, 1)
            );

        // when & then
        mockMvc.perform(
                post(VERIFY_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com",
                            "verificationId": 1,
                            "code": "123456",
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verified").value(true))
            .andExpect(jsonPath("$.verificationId").value(1));

        verify(emailVerificationService)
            .confirmVerificationCode(request);
    }

    @Test
    @DisplayName("잘못된 이메일 형식은 요청할 수 없다")
    void sendVerificationCodeInvalidEmail() throws Exception {

        mockMvc.perform(
                post(SEND_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "invalid-email",
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("이메일이 누락되면 요청할 수 없다")
    void sendVerificationCodeMissingEmail() throws Exception {

        mockMvc.perform(
                post(SEND_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("인증 목적이 누락되면 요청할 수 없다")
    void sendVerificationCodeMissingPurpose() throws Exception {

        mockMvc.perform(
                post(SEND_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com"
                        }
                        """)
            )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("회원가입 이외의 인증 목적은 허용하지 않는다")
    void sendVerificationCodeInvalidPurpose() throws Exception {

        mockMvc.perform(
                post(SEND_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com",
                            "purpose": "FIND_ID"
                        }
                        """)
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_PURPOSE"));

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("인증번호는 숫자 6자리여야 한다")
    void confirmVerificationCodeInvalidFormat() throws Exception {

        mockMvc.perform(
                post(VERIFY_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com",
                            "verificationId": 1,
                            "code": "12345",
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("이미 가입된 이메일은 회원가입 인증을 요청할 수 없다")
    void sendVerificationCodeEmailAlreadyExists() throws Exception {

        // given
        EmailVerificationRequest request =
            new EmailVerificationRequest(
                "test@example.com",
                VerificationPurpose.SIGNUP
            );

        given(emailVerificationService.sendVerificationCode(request))
            .willThrow(
                new EmailVerificationException(
                    EmailVerificationError.EMAIL_ALREADY_EXISTS
                )
            );

        // when & then
        mockMvc.perform(
                post(SEND_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com",
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isConflict())
            .andExpect(
                jsonPath("$.code").value("EMAIL_ALREADY_EXISTS")
            );
    }

    @Test
    @DisplayName("인증번호가 일치하지 않으면 인증에 실패한다")
    void confirmVerificationCodeInvalidCode() throws Exception {

        // given
        EmailVerificationConfirmRequest request =
            new EmailVerificationConfirmRequest(
                "test@example.com",
                1,
                "999999",
                VerificationPurpose.SIGNUP
            );

        given(emailVerificationService.confirmVerificationCode(request))
            .willThrow(
                new EmailVerificationException(
                    EmailVerificationError.INVALID_CODE
                )
            );

        // when & then
        mockMvc.perform(
                post(VERIFY_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com",
                            "verificationId": 1,
                            "code": "999999",
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_CODE"));
    }

    @Test
    @DisplayName("인증 시도 횟수를 초과하면 인증할 수 없다")
    void confirmVerificationCodeAttemptLimitExceeded() throws Exception {

        // given
        EmailVerificationConfirmRequest request =
            new EmailVerificationConfirmRequest(
                "test@example.com",
                1,
                "123456",
                VerificationPurpose.SIGNUP
            );

        given(emailVerificationService.confirmVerificationCode(request))
            .willThrow(
                new EmailVerificationException(
                    EmailVerificationError.ATTEMPT_LIMIT_EXCEEDED
                )
            );

        // when & then
        mockMvc.perform(
                post(VERIFY_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "email": "test@example.com",
                            "verificationId": 1,
                            "code": "123456",
                            "purpose": "SIGNUP"
                        }
                        """)
            )
            .andExpect(status().isTooManyRequests())
            .andExpect(
                jsonPath("$.code").value("ATTEMPT_LIMIT_EXCEEDED")
            );

    }
    @Test
    @DisplayName("재발송 제한 시간 내 요청하면 HTTP 429를 반환한다")
    void sendVerificationCodeResendTooSoon() throws Exception {

        EmailVerificationRequest request =
            new EmailVerificationRequest(
                "test@example.com",
                VerificationPurpose.SIGNUP
            );

        given(emailVerificationService.sendVerificationCode(request))
            .willThrow(
                new EmailVerificationException(
                    EmailVerificationError.RESEND_TOO_SOON
                )
            );

        mockMvc.perform(
                post(SEND_URL).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                    {
                        "email": "test@example.com",
                        "purpose": "SIGNUP"
                    }
                    """)
            )
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("RESEND_TOO_SOON"));
    }
}
