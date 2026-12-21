package com.moadakku.user.service;

import org.assertj.core.api.ThrowableAssert;
import com.moadakku.user.dto.EmailVerificationRequest;
import com.moadakku.user.dto.EmailVerificationResponse;
import com.moadakku.user.dto.EmailVerificationConfirmRequest;
import com.moadakku.user.dto.EmailVerificationConfirmResponse;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.enums.EmailVerificationError;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.EmailVerificationException;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailVerificationServiceTest {

    private static final String EMAIL = "test@example.com";
    private static final String CODE = "123456";
    private static final Integer VERIFICATION_ID = 1;

    private EmailVerificationRepository emailVerificationRepository;
    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private EmailSenderService emailSenderService;

    private EmailVerificationService emailVerificationService;

    @BeforeEach
    void setUp() {

        emailVerificationRepository =
            mock(EmailVerificationRepository.class);

        userRepository = mock(UserRepository.class);

        passwordEncoder = new BCryptPasswordEncoder();

        emailSenderService = mock(EmailSenderService.class);

        emailVerificationService = new EmailVerificationService(
            emailVerificationRepository,
            userRepository,
            passwordEncoder,
            emailSenderService
        );
    }

    // ========================================
    // 인증코드 발송 테스트
    // ========================================

    @Test
    @DisplayName("인증코드 발송 성공")
    void sendVerificationCodeSuccess() {

        mockSave();

        EmailVerificationResponse response =
            emailVerificationService.sendVerificationCode(
                createRequest()
            );

        assertThat(response.verificationId())
            .isEqualTo(VERIFICATION_ID);

        assertThat(response.expiresIn())
            .isEqualTo(300);

        verify(emailVerificationRepository)
            .save(any(EmailVerification.class));

        verify(emailSenderService)
            .sendVerificationCode(eq(EMAIL), anyString());
    }

    @Test
    @DisplayName("인증코드는 숫자 6자리로 생성된다")
    void verificationCodeHasSixDigits() {

        mockSave();

        emailVerificationService.sendVerificationCode(
            createRequest()
        );

        ArgumentCaptor<String> codeCaptor =
            ArgumentCaptor.forClass(String.class);

        verify(emailSenderService)
            .sendVerificationCode(
                eq(EMAIL),
                codeCaptor.capture()
            );

        assertThat(codeCaptor.getValue())
            .matches("[0-9]{6}");
    }

    @Test
    @DisplayName("인증코드는 BCrypt로 암호화하여 저장한다")
    void verificationCodeIsEncoded() {

        mockSave();

        emailVerificationService.sendVerificationCode(
            createRequest()
        );

        ArgumentCaptor<EmailVerification> entityCaptor =
            ArgumentCaptor.forClass(EmailVerification.class);

        ArgumentCaptor<String> codeCaptor =
            ArgumentCaptor.forClass(String.class);

        verify(emailVerificationRepository)
            .save(entityCaptor.capture());

        verify(emailSenderService)
            .sendVerificationCode(
                eq(EMAIL),
                codeCaptor.capture()
            );

        String rawCode = codeCaptor.getValue();

        String codeHash =
            entityCaptor.getValue().getCodeHash();

        assertThat(codeHash)
            .isNotEqualTo(rawCode)
            .hasSize(60);

        assertThat(
            passwordEncoder.matches(rawCode, codeHash)
        ).isTrue();
    }

    @Test
    @DisplayName("이미 가입된 이메일은 인증코드를 발송하지 않는다")
    void sendFailsWhenEmailAlreadyExists() {

        when(userRepository.existsByEmail(EMAIL))
            .thenReturn(true);

        assertError(
            EmailVerificationError.EMAIL_ALREADY_EXISTS,
            () -> emailVerificationService
                .sendVerificationCode(createRequest())
        );

        verifyNoInteractions(
            emailVerificationRepository,
            emailSenderService
        );
    }

    @Test
    @DisplayName("인증 목적이 없으면 발송에 실패한다")
    void sendFailsWhenPurposeIsNull() {

        EmailVerificationRequest request =
            new EmailVerificationRequest(EMAIL, null);

        assertError(
            EmailVerificationError.INVALID_PURPOSE,
            () -> emailVerificationService
                .sendVerificationCode(request)
        );

        verifyNoInteractions(
            emailVerificationRepository,
            emailSenderService
        );
    }

    @Test
    @DisplayName("이메일 발송 실패 시 예외가 발생한다")
    void sendFailsWhenMailSendingFails() {

        mockSave();

        doThrow(new MailSendException("Mail send failed"))
            .when(emailSenderService)
            .sendVerificationCode(eq(EMAIL), anyString());

        assertError(
            EmailVerificationError.EMAIL_SEND_FAILED,
            () -> emailVerificationService
                .sendVerificationCode(createRequest())
        );
    }

    // ========================================
    // 인증코드 확인 테스트
    // ========================================

    @Test
    @DisplayName("인증코드 확인 성공")
    void confirmVerificationCodeSuccess() {

        EmailVerification verification =
            createVerification();

        mockFind(verification);

        EmailVerificationConfirmResponse response =
            emailVerificationService.confirmVerificationCode(
                createConfirmRequest()
            );

        assertThat(response.verified()).isTrue();

        assertThat(response.verificationId())
            .isEqualTo(VERIFICATION_ID);

        assertThat(verification.isVerified()).isTrue();

        assertThat(verification.getVerifiedAt())
            .isNotNull();

        assertThat(verification.getAttemptCount())
            .isZero();
    }

    @Test
    @DisplayName("인증 목적이 없으면 인증 확인에 실패한다")
    void confirmFailsWhenPurposeIsNull() {

        EmailVerificationConfirmRequest request =
            new EmailVerificationConfirmRequest(
                EMAIL,
                VERIFICATION_ID,
                CODE,
                null
            );

        assertError(
            EmailVerificationError.INVALID_PURPOSE,
            () -> emailVerificationService
                .confirmVerificationCode(request)
        );

        verifyNoInteractions(emailVerificationRepository);
    }

    @Test
    @DisplayName("인증 정보가 없으면 인증에 실패한다")
    void confirmFailsWhenVerificationNotFound() {

        when(emailVerificationRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                EMAIL,
                VerificationPurpose.SIGNUP
            ))
            .thenReturn(Optional.empty());

        assertError(
            EmailVerificationError.VERIFICATION_NOT_FOUND,
            () -> emailVerificationService
                .confirmVerificationCode(createConfirmRequest())
        );
    }

    @Test
    @DisplayName("이전 인증 ID를 사용하면 인증에 실패한다")
    void confirmFailsWhenVerificationIdIsInvalid() {

        mockFind(createVerification());

        EmailVerificationConfirmRequest request =
            new EmailVerificationConfirmRequest(
                EMAIL,
                2,
                CODE,
                VerificationPurpose.SIGNUP
            );

        assertError(
            EmailVerificationError.INVALID_VERIFICATION,
            () -> emailVerificationService
                .confirmVerificationCode(request)
        );
    }

    @Test
    @DisplayName("인증 유효시간이 만료되면 인증에 실패한다")
    void confirmFailsWhenVerificationExpired() {

        EmailVerification verification =
            createVerification(
                LocalDateTime.now().minusSeconds(1)
            );

        mockFind(verification);

        assertError(
            EmailVerificationError.VERIFICATION_EXPIRED,
            () -> emailVerificationService
                .confirmVerificationCode(createConfirmRequest())
        );
    }

    @Test
    @DisplayName("이미 인증된 정보는 다시 인증할 수 없다")
    void confirmFailsWhenAlreadyVerified() {

        EmailVerification verification =
            createVerification();

        verification.markVerified(LocalDateTime.now());

        mockFind(verification);

        assertError(
            EmailVerificationError.ALREADY_VERIFIED,
            () -> emailVerificationService
                .confirmVerificationCode(createConfirmRequest())
        );
    }

    @Test
    @DisplayName("이미 사용된 인증 정보는 다시 인증할 수 없다")
    void confirmFailsWhenAlreadyUsed() {

        EmailVerification verification =
            createVerification();

        LocalDateTime now = LocalDateTime.now();

        verification.markVerified(now);
        verification.markUsed(now);

        mockFind(verification);

        assertError(
            EmailVerificationError.ALREADY_USED,
            () -> emailVerificationService
                .confirmVerificationCode(createConfirmRequest())
        );
    }

    @Test
    @DisplayName("최대 인증 시도 횟수에 도달하면 인증에 실패한다")
    void confirmFailsWhenAttemptLimitReached() {

        EmailVerification verification =
            createVerification();

        for (int i = 0; i < 5; i++) {
            verification.increaseAttemptCount();
        }

        mockFind(verification);

        assertError(
            EmailVerificationError.ATTEMPT_LIMIT_EXCEEDED,
            () -> emailVerificationService
                .confirmVerificationCode(createConfirmRequest())
        );

        assertThat(verification.getAttemptCount())
            .isEqualTo(5);
    }

    @Test
    @DisplayName("인증코드가 일치하지 않으면 실패 횟수가 증가한다")
    void confirmFailsWhenCodeIsInvalid() {

        EmailVerification verification =
            createVerification();

        mockFind(verification);

        EmailVerificationConfirmRequest request =
            new EmailVerificationConfirmRequest(
                EMAIL,
                VERIFICATION_ID,
                "999999",
                VerificationPurpose.SIGNUP
            );

        assertError(
            EmailVerificationError.INVALID_CODE,
            () -> emailVerificationService
                .confirmVerificationCode(request)
        );

        assertThat(verification.getAttemptCount())
            .isEqualTo(1);

        assertThat(verification.isVerified()).isFalse();
    }
    @Test
    @DisplayName("30초 이내 재발송 요청은 거부한다")
    void resendFailsWithin30Seconds() {

        EmailVerification verification =
            createVerification();

        ReflectionTestUtils.setField(
            verification,
            "requestedAt",
            LocalDateTime.now().minusSeconds(30)
        );

        mockFind(verification);

        assertError(
            EmailVerificationError.RESEND_TOO_SOON,
            () -> emailVerificationService
                .sendVerificationCode(createRequest())
        );

        verify(emailVerificationRepository, never())
            .save(any(EmailVerification.class));

        verifyNoInteractions(emailSenderService);
    }

    @Test
    @DisplayName("59초 경과 후 재발송 요청은 거부한다")
    void resendFailsWithin59Seconds() {

        EmailVerification verification =
            createVerification();

        ReflectionTestUtils.setField(
            verification,
            "requestedAt",
            LocalDateTime.now().minusSeconds(59)
        );

        mockFind(verification);

        assertError(
            EmailVerificationError.RESEND_TOO_SOON,
            () -> emailVerificationService
                .sendVerificationCode(createRequest())
        );

        verify(emailVerificationRepository, never())
            .save(any(EmailVerification.class));

        verifyNoInteractions(emailSenderService);
    }

    @Test
    @DisplayName("60초 경과 후 재발송 요청은 성공한다")
    void resendSucceedsAfter60Seconds() {

        EmailVerification verification =
            createVerification();

        ReflectionTestUtils.setField(
            verification,
            "requestedAt",
            LocalDateTime.now().minusSeconds(61)
        );

        mockFind(verification);
        mockSave();

        EmailVerificationResponse response =
            emailVerificationService.sendVerificationCode(
                createRequest()
            );

        assertThat(response.verificationId())
            .isEqualTo(VERIFICATION_ID);

        assertThat(response.expiresIn())
            .isEqualTo(300);

        verify(emailVerificationRepository)
            .save(any(EmailVerification.class));

        verify(emailSenderService)
            .sendVerificationCode(eq(EMAIL), anyString());
    }

    // ========================================
    // 테스트 공통 메서드
    // ========================================

    private EmailVerificationRequest createRequest() {

        return new EmailVerificationRequest(
            EMAIL,
            VerificationPurpose.SIGNUP
        );
    }

    private EmailVerificationConfirmRequest
    createConfirmRequest() {

        return new EmailVerificationConfirmRequest(
            EMAIL,
            VERIFICATION_ID,
            CODE,
            VerificationPurpose.SIGNUP
        );
    }

    private EmailVerification createVerification() {

        return createVerification(
            LocalDateTime.now().plusMinutes(5)
        );
    }

    private EmailVerification createVerification(
        LocalDateTime expiresAt
    ) {

        EmailVerification verification =
            new EmailVerification(
                EMAIL,
                passwordEncoder.encode(CODE),
                expiresAt,
                VerificationPurpose.SIGNUP
            );

        ReflectionTestUtils.setField(
            verification,
            "id",
            VERIFICATION_ID
        );

        return verification;
    }

    private void mockSave() {

        when(emailVerificationRepository
            .save(any(EmailVerification.class)))
            .thenAnswer(invocation -> {

                EmailVerification verification =
                    invocation.getArgument(0);

                ReflectionTestUtils.setField(
                    verification,
                    "id",
                    VERIFICATION_ID
                );

                return verification;
            });
    }

    private void mockFind(
        EmailVerification verification
    ) {

        when(emailVerificationRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                EMAIL,
                VerificationPurpose.SIGNUP
            ))
            .thenReturn(Optional.of(verification));
    }

    private void assertError(
        EmailVerificationError expectedError,
        ThrowableAssert.ThrowingCallable callable
    ) {

        assertThatThrownBy(callable)
            .isInstanceOfSatisfying(
                EmailVerificationException.class,
                exception -> assertThat(exception.getError())
                    .isEqualTo(expectedError)
            );
    }
}
