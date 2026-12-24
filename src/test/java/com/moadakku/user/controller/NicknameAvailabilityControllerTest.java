package com.moadakku.user.controller;

import com.moadakku.common.security.EmailVerificationSecurityConfig;
import com.moadakku.user.dto.NicknameAvailabilityResponse;
import com.moadakku.user.service.NicknameAvailabilityService;
import com.moadakku.common.security.KakaoAuthenticationFailureHandler;
import com.moadakku.common.security.KakaoAuthenticationSuccessHandler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NicknameAvailabilityController.class)
@Import(EmailVerificationSecurityConfig.class)
class NicknameAvailabilityControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.moadakku.common.security.PersistentLoginTokenService persistentLoginTokenService;
    @MockitoBean private KakaoAuthenticationSuccessHandler kakaoAuthenticationSuccessHandler;
    @MockitoBean private KakaoAuthenticationFailureHandler kakaoAuthenticationFailureHandler;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.moadakku.user.repository.UserRepository userRepository;


    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NicknameAvailabilityService service;

    @Test
    @DisplayName("비로그인 사용자도 닉네임 사용 가능 여부를 확인할 수 있다")
    void availableNickname() throws Exception {

        when(service.checkAvailability("sodam"))
            .thenReturn(new NicknameAvailabilityResponse(true));

        mockMvc.perform(
                get("/api/auth/nicknames/availability")
                    .param("nickname", "sodam")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(true));

        verify(service).checkAvailability("sodam");
    }

    @Test
    @DisplayName("이미 사용 중인 닉네임은 false를 반환한다")
    void duplicatedNickname() throws Exception {

        when(service.checkAvailability("sodam"))
            .thenReturn(new NicknameAvailabilityResponse(false));

        mockMvc.perform(
                get("/api/auth/nicknames/availability")
                    .param("nickname", "sodam")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(false));

        verify(service).checkAvailability("sodam");
    }

    @Test
    @DisplayName("닉네임 파라미터 누락 시 400을 반환한다")
    void missingNickname() throws Exception {

        mockMvc.perform(
                get("/api/auth/nicknames/availability")
            )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("빈 닉네임 입력 시 400을 반환한다")
    void emptyNickname() throws Exception {

        when(service.checkAvailability(""))
            .thenThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST
            ));

        mockMvc.perform(
                get("/api/auth/nicknames/availability")
                    .param("nickname", "")
            )
            .andExpect(status().isBadRequest());

        verify(service).checkAvailability("");
    }

    @Test
    @DisplayName("1자 닉네임 입력 시 400을 반환한다")
    void nicknameTooShort() throws Exception {

        when(service.checkAvailability("a"))
            .thenThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST
            ));

        mockMvc.perform(
                get("/api/auth/nicknames/availability")
                    .param("nickname", "a")
            )
            .andExpect(status().isBadRequest());

        verify(service).checkAvailability("a");
    }

    @Test
    @DisplayName("최소 길이 2자 닉네임 허용")
    void minimumLengthNickname() throws Exception {
        assertAvailableNickname("ab");
    }

    @Test
    @DisplayName("최대 길이 20자 닉네임 허용")
    void maximumLengthNickname() throws Exception {
        assertAvailableNickname("a".repeat(20));
    }

    private void assertAvailableNickname(String nickname)
            throws Exception {

        when(service.checkAvailability(nickname))
            .thenReturn(new NicknameAvailabilityResponse(true));

        mockMvc.perform(
                get("/api/auth/nicknames/availability")
                    .param("nickname", nickname)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(true));

        verify(service).checkAvailability(nickname);
    }

    @Test
    @DisplayName("20자를 초과한 닉네임 입력 시 400을 반환한다")
    void nicknameTooLong() throws Exception {

        String nickname = "a".repeat(21);

        when(service.checkAvailability(nickname))
            .thenThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST
            ));

        mockMvc.perform(
                get("/api/auth/nicknames/availability")
                    .param("nickname", nickname)
            )
            .andExpect(status().isBadRequest());

        verify(service).checkAvailability(nickname);
    }
}
