package com.moadakku.user.controller;

import com.moadakku.common.security.EmailVerificationSecurityConfig;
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

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EmailVerificationController.class)
@Import(EmailVerificationSecurityConfig.class)
class EmailVerificationSecurityTest {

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

    @Test
    @DisplayName("공개 이메일 인증 POST도 CSRF 토큰 없이는 차단된다")
    void emailVerificationPostRequiresCsrfToken() throws Exception {
        mockMvc.perform(
                post("/api/auth/email-verifications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}")
            )
            .andExpect(status().isForbidden());

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("이메일 인증 이외의 경로는 비로그인 접근이 차단된다")
    void protectedApiRequiresAuthentication() throws Exception {

        mockMvc.perform(
                get("/posts/1")
                    .accept(MediaType.APPLICATION_JSON)
            )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("이메일 인증 이외의 POST 요청은 CSRF 보호가 유지된다")
    void protectedPostRequiresCsrfToken() throws Exception {

        mockMvc.perform(
                post("/posts")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}")
            )
            .andExpect(status().isForbidden());

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("이메일 인증 경로라도 GET 요청은 공개하지 않는다")
    void emailVerificationGetRequiresAuthentication() throws Exception {

        mockMvc.perform(
                get("/api/auth/email-verifications")
                    .accept(MediaType.APPLICATION_JSON)
            )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(emailVerificationService);
    }
}
