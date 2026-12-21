package com.moadakku.user.service;

import com.moadakku.user.dto.EmailVerificationRequest;
import lombok.extern.slf4j.Slf4j;
import com.moadakku.user.dto.EmailVerificationResponse;
import com.moadakku.user.dto.EmailVerificationConfirmRequest;
import com.moadakku.user.dto.EmailVerificationConfirmResponse;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.enums.EmailVerificationError;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.EmailVerificationException;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final int EXPIRES_IN = 300;
    private static final int RESEND_INTERVAL = 60;
    private static final SecureRandom SECURE_RANDOM =
        new SecureRandom();

    private final EmailVerificationRepository emailVerificationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailSenderService emailSenderService;

    // 이메일 인증코드 발송
    @Transactional
    public EmailVerificationResponse sendVerificationCode(
        EmailVerificationRequest request
    ) {

        String email = request.email();
        VerificationPurpose purpose = request.purpose();

        if (purpose == null) {
            throw new EmailVerificationException(
                EmailVerificationError.INVALID_PURPOSE
            );
        }

        // 회원가입 시 이미 가입된 이메일인지 확인
        if (purpose == VerificationPurpose.SIGNUP
            && userRepository.existsByEmail(email)) {

            throw new EmailVerificationException(
                EmailVerificationError.EMAIL_ALREADY_EXISTS
            );
        }
        // 동일 이메일 및 인증 목적의 재발송 제한 검사
        emailVerificationRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                email,
                purpose
            )
            .ifPresent(previousVerification -> {

                if (LocalDateTime.now().isBefore(
                    previousVerification.getRequestedAt()
                        .plusSeconds(RESEND_INTERVAL)
                )) {
                    throw new EmailVerificationException(
                        EmailVerificationError.RESEND_TOO_SOON
                    );
                }
            });

        // 숫자 6자리 인증코드 생성
        String code = generateVerificationCode();

        // 인증코드 암호화
        String codeHash = passwordEncoder.encode(code);

        LocalDateTime now = LocalDateTime.now();

        emailVerificationRepository.expirePendingCodes(email, purpose, now);

        EmailVerification verification = new EmailVerification(
            email,
            codeHash,
            now.plusSeconds(EXPIRES_IN),
            purpose
        );

        // 인증 정보 저장
        EmailVerification savedVerification =
            emailVerificationRepository.save(verification);

        // 이메일 발송
        try {
            emailSenderService.sendVerificationCode(email, code);
        } catch (MailException e) {

            log.error("SMTP 발송 실패: {}", e.getClass().getName());
            log.error("SMTP 오류 상세", e);

            throw new EmailVerificationException(
                EmailVerificationError.EMAIL_SEND_FAILED,
                e
            );
        }

        return new EmailVerificationResponse(
            savedVerification.getId(),
            EXPIRES_IN
        );
    }

    // 이메일 인증코드 확인
    @Transactional(
        noRollbackFor = EmailVerificationException.class
    )
    public EmailVerificationConfirmResponse confirmVerificationCode(
        EmailVerificationConfirmRequest request
    ) {

        if (request.purpose() == null) {
            throw new EmailVerificationException(
                EmailVerificationError.INVALID_PURPOSE
            );
        }

        // 이메일과 인증 목적에 해당하는 최신 인증 정보 조회
        EmailVerification verification =
            emailVerificationRepository
                .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                    request.email(),
                    request.purpose()
                )
                .orElseThrow(() ->
                    new EmailVerificationException(
                        EmailVerificationError.VERIFICATION_NOT_FOUND
                    )
                );

        // 이전에 발급된 인증 정보인지 확인
        if (!verification.getId().equals(request.verificationId())) {
            throw new EmailVerificationException(
                EmailVerificationError.INVALID_VERIFICATION
            );
        }

        LocalDateTime now = LocalDateTime.now();

        // 인증 상태 검사
        validateVerification(verification, now);

        // 인증코드 일치 여부 확인
        if (!passwordEncoder.matches(
            request.code(),
            verification.getCodeHash()
        )) {

            verification.increaseAttemptCount();

            throw new EmailVerificationException(
                EmailVerificationError.INVALID_CODE
            );
        }

        // 인증 성공 처리
        verification.markVerified(now);

        return new EmailVerificationConfirmResponse(
            true,
            verification.getId()
        );
    }

    // 인증 상태 검사
    private void validateVerification(
        EmailVerification verification,
        LocalDateTime now
    ) {

        if (verification.isUsed()) {
            throw new EmailVerificationException(
                EmailVerificationError.ALREADY_USED
            );
        }

        if (verification.isVerified()) {
            throw new EmailVerificationException(
                EmailVerificationError.ALREADY_VERIFIED
            );
        }

        if (verification.isExpired(now)) {
            throw new EmailVerificationException(
                EmailVerificationError.VERIFICATION_EXPIRED
            );
        }

        if (verification.isAttemptLimitReached()) {
            throw new EmailVerificationException(
                EmailVerificationError.ATTEMPT_LIMIT_EXCEEDED
            );
        }
    }

    // 숫자 6자리 인증코드 생성
    private String generateVerificationCode() {
        return String.format(
            Locale.ROOT,
            "%06d",
            SECURE_RANDOM.nextInt(1_000_000)
        );
    }
}
