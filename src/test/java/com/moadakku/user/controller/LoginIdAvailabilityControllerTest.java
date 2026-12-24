package com.moadakku.user.controller;

import com.moadakku.common.security.EmailVerificationSecurityConfig;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.LoginIdAvailabilityService;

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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LoginIdAvailabilityController.class)
@Import({
    EmailVerificationSecurityConfig.class,
    LoginIdAvailabilityService.class
})
class LoginIdAvailabilityControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.moadakku.common.security.PersistentLoginTokenService persistentLoginTokenService;
    @MockitoBean private KakaoAuthenticationSuccessHandler kakaoAuthenticationSuccessHandler;
    @MockitoBean private KakaoAuthenticationFailureHandler kakaoAuthenticationFailureHandler;

    private static final String URL =
            "/api/auth/login-ids/availability";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    @DisplayName("비로그인 사용자가 사용 가능한 아이디를 조회한다")
    void availableLoginId() throws Exception {
        when(userRepository.existsByLoginId("sodam12"))
                .thenReturn(false);

        mockMvc.perform(get(URL)
                .param("loginId", "sodam12")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(true));

        verify(userRepository).existsByLoginId("sodam12");
    }

    @Test
    @DisplayName("중복된 아이디는 available false를 반환한다")
    void duplicatedLoginId() throws Exception {
        when(userRepository.existsByLoginId("sodam12"))
                .thenReturn(true);

        mockMvc.perform(get(URL)
                .param("loginId", "sodam12")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(false));

        verify(userRepository).existsByLoginId("sodam12");
    }

    @Test
    @DisplayName("잘못된 아이디 형식은 400을 반환한다")
    void invalidLoginId() throws Exception {
        mockMvc.perform(get(URL)
                .param("loginId", "ABC!")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("아이디 파라미터 누락 시 400을 반환한다")
    void missingLoginId() throws Exception {
        mockMvc.perform(get(URL)
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("다른 보호 경로는 비로그인 접근이 차단된다")
    void protectedApiRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/posts/1")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("POST 요청의 CSRF 보호가 유지된다")
    void postRequiresCsrfToken() throws Exception {
        mockMvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isForbidden());

        verifyNoInteractions(userRepository);
    }
}
