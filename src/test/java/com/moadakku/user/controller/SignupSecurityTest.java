package com.moadakku.user.controller;

import com.moadakku.common.security.EmailVerificationSecurityConfig;
import com.moadakku.common.security.KakaoAuthenticationFailureHandler;
import com.moadakku.common.security.KakaoAuthenticationSuccessHandler;
import com.moadakku.user.dto.SignupRequestDto;
import com.moadakku.user.service.PreferenceService;
import com.moadakku.user.service.UserService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@Import(EmailVerificationSecurityConfig.class)
class SignupSecurityTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.moadakku.common.security.PersistentLoginTokenService persistentLoginTokenService;


    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.moadakku.user.repository.UserRepository userRepository;


    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private PreferenceService preferenceService;

    @MockitoBean
    private KakaoAuthenticationSuccessHandler kakaoAuthenticationSuccessHandler;

    @MockitoBean
    private KakaoAuthenticationFailureHandler kakaoAuthenticationFailureHandler;

    @Test
    @DisplayName("비로그인 사용자는 유효한 CSRF 토큰으로 회원가입할 수 있다")
    void anonymousSignupWithCsrf() throws Exception {

        mockMvc.perform(
                signupRequest().with(csrf())
            )
            .andExpect(status().isSeeOther())
            .andExpect(header().string("Location", "/auth/login"));

        verify(userService).registerUser(any(SignupRequestDto.class));
    }

    @Test
    @DisplayName("CSRF 토큰이 없는 회원가입 요청은 차단된다")
    void signupWithoutCsrf() throws Exception {

        mockMvc.perform(signupRequest())
            .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("잘못된 CSRF 토큰을 사용한 회원가입 요청은 차단된다")
    void signupWithInvalidCsrf() throws Exception {

        mockMvc.perform(
                signupRequest().with(csrf().useInvalidToken())
            )
            .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    private MockHttpServletRequestBuilder signupRequest() {

        return post("/auth/signup")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .param("loginId", "sodam12")
            .param("password", "Demo123!")
            .param("passwordConfirm", "Demo123!")
            .param("nickname", "sodam")
            .param("email", "test@example.com")
            .param("verificationId", "1");
    }
}