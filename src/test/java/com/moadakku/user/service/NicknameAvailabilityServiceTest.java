package com.moadakku.user.service;

import com.moadakku.user.dto.NicknameAvailabilityResponse;
import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class NicknameAvailabilityServiceTest {

    private UserRepository userRepository;
    private NicknameAvailabilityService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        service = new NicknameAvailabilityService(userRepository);
    }

    @Test
    @DisplayName("사용 가능한 닉네임")
    void availableNickname() {
        when(userRepository.existsByNickname("sodam"))
            .thenReturn(false);

        NicknameAvailabilityResponse response =
            service.checkAvailability("sodam");

        assertThat(response.available()).isTrue();

        verify(userRepository).existsByNickname("sodam");
    }

    @Test
    @DisplayName("이미 사용 중인 닉네임")
    void duplicatedNickname() {
        when(userRepository.existsByNickname("sodam"))
            .thenReturn(true);

        NicknameAvailabilityResponse response =
            service.checkAvailability("sodam");

        assertThat(response.available()).isFalse();

        verify(userRepository).existsByNickname("sodam");
    }

    @Test
    @DisplayName("로그인한 회원은 지금 쓰는 내 닉네임을 중복으로 보지 않는다")
    void myNickname() {
        when(userRepository.existsByNickname("sodam")).thenReturn(true);
        when(userRepository.existsByNicknameAndIdNot("sodam", 1)).thenReturn(false);
        when(userRepository.existsByNicknameAndIdNot("sodam", 2)).thenReturn(true);

        assertThat(service.checkAvailability("sodam", 1).available()).isTrue();
        assertThat(service.checkAvailability("sodam", 2).available()).isFalse();
    }

    @Test
    @DisplayName("닉네임이 null인 경우")
    void nullNickname() {
        assertInvalidNickname(null);
    }

    @Test
    @DisplayName("닉네임이 빈 문자열인 경우")
    void emptyNickname() {
        assertInvalidNickname("");
    }

    @Test
    @DisplayName("닉네임이 공백으로만 구성된 경우")
    void blankNickname() {
        assertInvalidNickname("   ");
    }

    @Test
    @DisplayName("닉네임이 20자를 초과하는 경우")
    void nicknameTooLong() {
        assertInvalidNickname("a".repeat(21));
    }

    @Test
    @DisplayName("닉네임 최소 길이 2자 허용")
    void minimumLengthNickname() {
        assertThat(service.checkAvailability("ab").available())
            .isTrue();

        verify(userRepository).existsByNickname("ab");
    }

    @Test
    @DisplayName("닉네임 최대 길이 20자 허용")
    void maximumLengthNickname() {
        String nickname = "a".repeat(20);

        assertThat(service.checkAvailability(nickname).available())
            .isTrue();

        verify(userRepository).existsByNickname(nickname);
    }

    @Test
    @DisplayName("닉네임이 1자인 경우")
    void nicknameTooShort() {
        assertInvalidNickname("a");
    }

    private void assertInvalidNickname(String nickname) {
        assertThatThrownBy(() -> service.checkAvailability(nickname))
            .isInstanceOfSatisfying(
                ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST)
            );

        verifyNoInteractions(userRepository);
    }
}