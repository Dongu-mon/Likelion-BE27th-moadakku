package com.moadakku.user.service;

import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginIdAvailabilityServiceTest {

    private UserRepository userRepository;
    private LoginIdAvailabilityService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        service = new LoginIdAvailabilityService(userRepository);
    }

    @Test
    void availableLoginId() {
        when(userRepository.existsByLoginId("sodam12"))
                .thenReturn(false);

        assertTrue(service.checkAvailability("sodam12").available());

        verify(userRepository).existsByLoginId("sodam12");
    }

    @Test
    void duplicatedLoginId() {
        when(userRepository.existsByLoginId("sodam12"))
                .thenReturn(true);

        assertFalse(service.checkAvailability("sodam12").available());

        verify(userRepository).existsByLoginId("sodam12");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "abcd",
        "1234",
        "abcdefghijklmnopqrst"
    })
    void validLoginId(String loginId) {
        when(userRepository.existsByLoginId(loginId))
                .thenReturn(false);

        assertTrue(service.checkAvailability(loginId).available());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "abc",
        "abcdefghijklmnopqrstu",
        "ABC123",
        "abc!123",
        "abc 123",
        " abcd",
        "abcd "
    })
    void invalidLoginId(String loginId) {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.checkAvailability(loginId)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(userRepository);
    }
}