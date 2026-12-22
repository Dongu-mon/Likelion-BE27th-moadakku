package com.moadakku.user.controller;

import com.moadakku.user.dto.SignupRequestDto;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.exception.SignupExceptionHandler;
import com.moadakku.user.service.PreferenceService;
import com.moadakku.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserControllerTest {

    private MockMvc mockMvc;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);

        mockMvc = MockMvcBuilders
            .standaloneSetup(new UserController(userService, mock(PreferenceService.class)))
            .setControllerAdvice(new SignupExceptionHandler())
            .build();
    }

    @Test
    @DisplayName("일반 회원가입 성공 시 로그인 화면으로 이동")
    void signupSuccess() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isSeeOther())
            .andExpect(header().string("Location", "/auth/login"));

        verify(userService).registerUser(any(SignupRequestDto.class));
    }

    @Test
    @DisplayName("아이디 형식 오류")
    void invalidLoginId() throws Exception {
        mockMvc.perform(signupRequest(
                "AB", "Demo123!", "Demo123!",
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("비밀번호 길이 오류")
    void invalidPasswordLength() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Ab1!", "Ab1!",
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("비밀번호 영문 누락")
    void passwordWithoutLetter() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "1234567!", "1234567!",
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("비밀번호 숫자 누락")
    void passwordWithoutNumber() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Abcdefg!", "Abcdefg!",
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("닉네임 누락")
    void missingNickname() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "", "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("이메일 형식 오류")
    void invalidEmail() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "sodam", "invalid-email", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("이메일 인증 ID 누락")
    void missingVerificationId() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "sodam", "test@example.com", ""
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("회원가입 검증 실패 시 400 응답")
    void signupValidationFailure() throws Exception {
        when(userService.registerUser(any(SignupRequestDto.class)))
            .thenThrow(new SignupException(
                SignupException.Reason.VALIDATION,
                "이메일 인증을 완료해야 합니다."
            ));

        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("회원가입 중복 충돌 시 409 응답")
    void signupConflict() throws Exception {
        when(userService.registerUser(any(SignupRequestDto.class)))
            .thenThrow(new SignupException(
                SignupException.Reason.CONFLICT,
                "이미 사용 중인 아이디입니다."
            ));

        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("비밀번호 특수문자 누락")
    void passwordWithoutSpecialCharacter() throws Exception {
        assertInvalidPassword("Demo1234");
    }

    @Test
    @DisplayName("허용되지 않은 특수문자 사용")
    void passwordWithForbiddenSpecialCharacter() throws Exception {
        assertInvalidPassword("Demo123?");
    }

    @Test
    @DisplayName("허용 및 비허용 특수문자 혼합 사용")
    void passwordWithMixedSpecialCharacters() throws Exception {
        assertInvalidPassword("Demo123!_");
    }

    @Test
    @DisplayName("지정된 특수문자 8종 모두 허용")
    void passwordWithAllowedSpecialCharacters() throws Exception {
        for (char special : "!@#$%^&*".toCharArray()) {
            String password = "Demo123" + special;

            mockMvc.perform(signupRequest(
                    "sodam12", password, password,
                    "sodam", "test@example.com", "1"
                ))
                .andExpect(status().isSeeOther());
        }

        verify(userService, times(8))
            .registerUser(any(SignupRequestDto.class));
    }

    @Test
    @DisplayName("닉네임 1자 거부")
    void nicknameTooShort() throws Exception {
        assertInvalidNickname("a");
    }

    @Test
    @DisplayName("닉네임 21자 거부")
    void nicknameTooLong() throws Exception {
        assertInvalidNickname("a".repeat(21));
    }

    @Test
    @DisplayName("닉네임 최소 길이 2자 허용")
    void minimumLengthNickname() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "ab", "test@example.com", "1"
            ))
            .andExpect(status().isSeeOther());

        verify(userService).registerUser(any(SignupRequestDto.class));
    }

    @Test
    @DisplayName("닉네임 최대 길이 20자 허용")
    void maximumLengthNickname() throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                "a".repeat(20), "test@example.com", "1"
            ))
            .andExpect(status().isSeeOther());

        verify(userService).registerUser(any(SignupRequestDto.class));
    }

    private void assertInvalidPassword(String password) throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", password, password,
                "sodam", "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    private void assertInvalidNickname(String nickname) throws Exception {
        mockMvc.perform(signupRequest(
                "sodam12", "Demo123!", "Demo123!",
                nickname, "test@example.com", "1"
            ))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    private MockHttpServletRequestBuilder signupRequest(
            String loginId,
            String password,
            String passwordConfirm,
            String nickname,
            String email,
            String verificationId) {

        return post("/auth/signup")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .param("loginId", loginId)
            .param("password", password)
            .param("passwordConfirm", passwordConfirm)
            .param("nickname", nickname)
            .param("email", email)
            .param("verificationId", verificationId);
    }
}