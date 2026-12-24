package com.moadakku.user.controller;

import com.moadakku.common.security.EmailVerificationSecurityConfig;
import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.dto.AccountRecoveryRequestDto.PasswordResetConfirmRequest;
import com.moadakku.user.dto.AccountRecoveryRequestDto.PasswordResetVerifyRequest;
import com.moadakku.user.enums.EmailVerificationError;
import com.moadakku.user.exception.EmailVerificationException;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.AccountRecoveryService;
import com.moadakku.user.service.AccountRecoveryService.PasswordResetGrant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.moadakku.common.security.KakaoAuthenticationFailureHandler;
import com.moadakku.common.security.KakaoAuthenticationSuccessHandler;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccountRecoveryController.class)
@Import(EmailVerificationSecurityConfig.class)
class AccountRecoveryControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private AccountRecoveryService service;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private PersistentLoginTokenService persistentLoginTokenService;
    @MockitoBean private KakaoAuthenticationSuccessHandler kakaoAuthenticationSuccessHandler;
    @MockitoBean private KakaoAuthenticationFailureHandler kakaoAuthenticationFailureHandler;

    private static final String VERIFY = "/api/auth/password-resets/verify";
    private static final String CONFIRM = "/api/auth/password-resets/confirm";
    private static final String VERIFY_JSON = """
        {"loginId":"sodam12","email":"test@example.com","verificationId":42,"code":"123456"}
        """;
    private static final String CONFIRM_JSON = """
        {"loginId":"sodam12","email":"test@example.com","verificationId":42,
        "newPassword":"NewPass123!","passwordConfirm":"NewPass123!"}
        """;

    @Test
    void resetRequiresCsrf() throws Exception {
        mockMvc.perform(post(VERIFY).contentType(MediaType.APPLICATION_JSON).content(VERIFY_JSON))
            .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void resetGrantIsOnlyAvailableInVerifiedSession() throws Exception {
        PasswordResetGrant grant = new PasswordResetGrant(1, "test@example.com", 42);

        when(service.verifyPasswordReset(any(PasswordResetVerifyRequest.class)))
            .thenReturn(grant);

        doThrow(new EmailVerificationException(EmailVerificationError.INVALID_VERIFICATION))
            .when(service).confirmPasswordReset(any(PasswordResetConfirmRequest.class), isNull());

        MockHttpSession session = (MockHttpSession) mockMvc.perform(
                post(VERIFY).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(VERIFY_JSON)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verified").value(true))
            .andReturn().getRequest().getSession(false);

        mockMvc.perform(post(CONFIRM).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(CONFIRM_JSON))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post(CONFIRM).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(CONFIRM_JSON))
            .andExpect(status().isNoContent());

        verify(service).confirmPasswordReset(any(PasswordResetConfirmRequest.class), eq(grant));
    }
}
