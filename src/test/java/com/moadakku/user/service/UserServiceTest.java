package com.moadakku.user.service;

import com.moadakku.color.dto.ColorResponseDto;
import com.moadakku.theme.dto.ThemeResponseDto;
import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.dto.PreferenceOptions;
import com.moadakku.user.dto.SignupRequestDto;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserServiceTest {

    private static final String LOGIN_ID = "sodam12";
    private static final String PASSWORD = "Demo123!";
    private static final String EMAIL = "test@example.com";
    private static final String NICKNAME = "sodam";
    private static final Integer VERIFICATION_ID = 1;
    private static final Integer COLOR_ID = 2;
    private static final Integer THEME_ID = 7;

    private EmailVerificationRepository emailVerificationRepository;
    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private PreferenceService preferenceService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        emailVerificationRepository =
            mock(EmailVerificationRepository.class);

        userRepository = mock(UserRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();

        preferenceService = mock(PreferenceService.class);
        when(preferenceService.getOptions()).thenReturn(new PreferenceOptions(
            List.of(new ColorResponseDto(COLOR_ID, "블루")),
            List.of(new ThemeResponseDto(THEME_ID, "빈티지"))));

        userService = new UserService(
            emailVerificationRepository,
            userRepository,
            passwordEncoder,
            mock(PersistentLoginTokenService.class),
            preferenceService
        );
    }

    @Test
    @DisplayName("일반 회원가입 성공 및 인증 사용 처리")
    void signupSuccess() {
        EmailVerification verification = createVerification();
        verification.markVerified(LocalDateTime.now());

        mockVerification(verification);

        when(userRepository.save(any(User.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        User user = userService.registerUser(createRequest());

        assertThat(user.getLoginId()).isEqualTo(LOGIN_ID);
        assertThat(user.getEmail()).isEqualTo(EMAIL);
        assertThat(user.getNickname()).isEqualTo(NICKNAME);
        assertThat(user.getSignupType()).isEqualTo(SignupType.NORMAL);

        assertThat(user.getPasswordHash()).isNotEqualTo(PASSWORD);

        assertThat(passwordEncoder.matches(
            PASSWORD, user.getPasswordHash()
        )).isTrue();

        assertThat(verification.isUsed()).isTrue();

        verify(userRepository).save(any(User.class));
        verify(preferenceService).save(user, COLOR_ID, THEME_ID);
    }

    @Test
    @DisplayName("선호 색상·테마를 고르지 않거나 목록에 없는 값이면 가입할 수 없다")
    void invalidPreference() {
        for (Integer themeId : new Integer[]{null, 99}) {
            SignupRequestDto request = new SignupRequestDto(
                LOGIN_ID, PASSWORD, PASSWORD,
                NICKNAME, EMAIL, VERIFICATION_ID, COLOR_ID, themeId
            );

            assertSignupFailure(
                request, SignupException.Reason.VALIDATION
            );
        }
    }

    @Test
    @DisplayName("비밀번호 확인 불일치")
    void passwordMismatch() {
        SignupRequestDto request = new SignupRequestDto(
            LOGIN_ID, PASSWORD, "Wrong123!",
            NICKNAME, EMAIL, VERIFICATION_ID, COLOR_ID, THEME_ID
        );

        assertSignupFailure(
            request, SignupException.Reason.VALIDATION
        );
    }

    @Test
    @DisplayName("아이디 중복")
    void duplicatedLoginId() {
        when(userRepository.existsByLoginId(LOGIN_ID))
            .thenReturn(true);

        assertSignupFailure(
            createRequest(), SignupException.Reason.CONFLICT
        );
    }

    @Test
    @DisplayName("닉네임 중복")
    void duplicatedNickname() {
        when(userRepository.existsByNickname(NICKNAME))
            .thenReturn(true);

        assertSignupFailure(
            createRequest(), SignupException.Reason.CONFLICT
        );
    }

    @Test
    @DisplayName("이메일 중복")
    void duplicatedEmail() {
        when(userRepository.existsByEmail(EMAIL))
            .thenReturn(true);

        assertSignupFailure(
            createRequest(), SignupException.Reason.CONFLICT
        );
    }

    @Test
    @DisplayName("이메일 인증정보 없음")
    void verificationNotFound() {
        when(emailVerificationRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                EMAIL, VerificationPurpose.SIGNUP
            ))
            .thenReturn(Optional.empty());

        assertSignupFailure(
            createRequest(), SignupException.Reason.VALIDATION
        );
    }

    @Test
    @DisplayName("최신 이메일 인증 ID 불일치")
    void verificationIdMismatch() {
        EmailVerification verification = createVerification();

        ReflectionTestUtils.setField(verification, "id", 2);

        mockVerification(verification);

        assertSignupFailure(
            createRequest(), SignupException.Reason.VALIDATION
        );
    }

    @Test
    @DisplayName("이메일 인증 미완료")
    void verificationNotCompleted() {
        mockVerification(createVerification());

        assertSignupFailure(
            createRequest(), SignupException.Reason.VALIDATION
        );
    }

    @Test
    @DisplayName("이메일 인증 유효시간 만료")
    void verificationExpired() {
        EmailVerification verification = createVerification();

        verification.markVerified(LocalDateTime.now());

        ReflectionTestUtils.setField(
            verification, "expiresAt",
            LocalDateTime.now().minusMinutes(1)
        );

        mockVerification(verification);

        assertSignupFailure(
            createRequest(), SignupException.Reason.VALIDATION
        );
    }

    @Test
    @DisplayName("이미 사용된 이메일 인증정보")
    void verificationAlreadyUsed() {
        EmailVerification verification = createVerification();

        verification.markVerified(LocalDateTime.now());
        verification.markUsed(LocalDateTime.now());

        mockVerification(verification);

        assertSignupFailure(
            createRequest(), SignupException.Reason.CONFLICT
        );
    }

    private SignupRequestDto createRequest() {
        return new SignupRequestDto(
            LOGIN_ID, PASSWORD, PASSWORD,
            NICKNAME, EMAIL, VERIFICATION_ID, COLOR_ID, THEME_ID
        );
    }

    private EmailVerification createVerification() {
        EmailVerification verification = new EmailVerification(
            EMAIL,
            passwordEncoder.encode("123456"),
            LocalDateTime.now().plusMinutes(5),
            VerificationPurpose.SIGNUP
        );

        ReflectionTestUtils.setField(
            verification, "id", VERIFICATION_ID
        );

        return verification;
    }

    private void mockVerification(
            EmailVerification verification) {

        when(emailVerificationRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                EMAIL, VerificationPurpose.SIGNUP
            ))
            .thenReturn(Optional.of(verification));
    }

    private void assertSignupFailure(
            SignupRequestDto request,
            SignupException.Reason reason) {

        assertThatThrownBy(() -> userService.registerUser(request))
            .isInstanceOfSatisfying(
                SignupException.class,
                exception -> assertThat(exception.getReason())
                    .isEqualTo(reason)
            );

        verify(userRepository, never()).save(any(User.class));
    }
}