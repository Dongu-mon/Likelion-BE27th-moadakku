package com.moadakku.user.service;

import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.dto.AccountRecoveryRequestDto.*;
import com.moadakku.user.dto.EmailVerificationConfirmRequest;
import com.moadakku.user.dto.EmailVerificationRequest;
import com.moadakku.user.dto.EmailVerificationResponse;
import com.moadakku.user.dto.LoginIdRecoveryResponse;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.EmailVerificationError;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.EmailVerificationException;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AccountRecoveryService {

    private final UserRepository userRepository;
    private final EmailVerificationRepository verificationRepository;
    private final EmailVerificationService emailVerificationService;
    private final PasswordEncoder passwordEncoder;
    private final PersistentLoginTokenService persistentLoginTokenService;

    // 서버 세션에만 보관하는 재설정 승인 정보
    public record PasswordResetGrant(
        Integer userId, String email, Integer verificationId
    ) {}

    @Transactional
    public EmailVerificationResponse requestLoginId(FindIdRequest request) {
        User user = findRecoverableUser(request.email());

        return emailVerificationService.sendVerificationCode(
            new EmailVerificationRequest(user.getEmail(), VerificationPurpose.FIND_ID)
        );
    }

    @Transactional(noRollbackFor = EmailVerificationException.class)
    public LoginIdRecoveryResponse verifyLoginId(FindIdVerifyRequest request) {
        User user = findRecoverableUser(request.email());

        emailVerificationService.confirmVerificationCode(
            new EmailVerificationConfirmRequest(
                user.getEmail(), request.verificationId(), request.code(),
                VerificationPurpose.FIND_ID
            )
        );

        EmailVerification verification = findLatestVerified(
            user.getEmail(), VerificationPurpose.FIND_ID, request.verificationId()
        );

        verification.markUsed(LocalDateTime.now());
        //카카오 계정 안내
        if (user.getSignupType() == SignupType.KAKAO) {
            return LoginIdRecoveryResponse.kakao();
        }
        return LoginIdRecoveryResponse.normal(user.getLoginId());
    }

    @Transactional
    public EmailVerificationResponse requestPasswordReset(PasswordResetRequest request) {
        User user = findPasswordAccount(request.loginId(), request.email());

        return emailVerificationService.sendVerificationCode(
            new EmailVerificationRequest(user.getEmail(), VerificationPurpose.RESET_PASSWORD)
        );
    }

    @Transactional(noRollbackFor = EmailVerificationException.class)
    public PasswordResetGrant verifyPasswordReset(PasswordResetVerifyRequest request) {
        User user = findPasswordAccount(request.loginId(), request.email());

        emailVerificationService.confirmVerificationCode(
            new EmailVerificationConfirmRequest(
                user.getEmail(), request.verificationId(), request.code(),
                VerificationPurpose.RESET_PASSWORD
            )
        );

        return new PasswordResetGrant(
            user.getId(), user.getEmail(), request.verificationId()
        );
    }

    @Transactional
    public void confirmPasswordReset(
            PasswordResetConfirmRequest request,
            PasswordResetGrant grant) {

        if (grant == null
                || !Objects.equals(grant.verificationId(), request.verificationId())) {
            throw error(EmailVerificationError.INVALID_VERIFICATION);
        }

        if (!Objects.equals(request.newPassword(), request.passwordConfirm())) {
            throw error(EmailVerificationError.PASSWORD_MISMATCH);
        }

        User user = userRepository.findByIdForUpdate(grant.userId())
            .filter(this::isPasswordAccount)
            .filter(account -> Objects.equals(account.getLoginId(), request.loginId()))
            .filter(account -> Objects.equals(account.getEmail(), grant.email()))
            .filter(account -> Objects.equals(account.getEmail(), request.email()))
            .orElseThrow(() -> error(EmailVerificationError.INVALID_VERIFICATION));

        EmailVerification verification = findLatestVerified(
            user.getEmail(), VerificationPurpose.RESET_PASSWORD, request.verificationId()
        );

        String newHash = passwordEncoder.encode(request.newPassword());

        LocalDateTime now = LocalDateTime.now();
        if (verification.isExpired(now)) {
            throw error(EmailVerificationError.VERIFICATION_EXPIRED);
        }

        user.changePassword(newHash);
        verification.markUsed(now);
        persistentLoginTokenService.revokeAll(user.getId());
    }

    private User findRecoverableUser(String email) {
        return userRepository.findByEmail(email)
            .filter(user -> user.getStatus() != UserStatus.WITHDRAWN)
            .orElseThrow(() -> error(EmailVerificationError.ACCOUNT_NOT_FOUND));
    }

    private User findPasswordAccount(String loginId, String email) {
        return userRepository.findByLoginId(loginId)
            .filter(this::isPasswordAccount)
            .filter(user -> Objects.equals(user.getEmail(), email))
            .orElseThrow(() -> error(EmailVerificationError.ACCOUNT_NOT_FOUND));
    }

    private boolean isPasswordAccount(User user) {
        return user.getStatus() != UserStatus.WITHDRAWN
            && user.getSignupType() == SignupType.NORMAL
            && user.getPasswordHash() != null;
    }

    private EmailVerification findLatestVerified(
            String email,
            VerificationPurpose purpose,
            Integer verificationId) {

        EmailVerification verification = verificationRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(email, purpose)
            .orElseThrow(() -> error(EmailVerificationError.INVALID_VERIFICATION));

        if (!Objects.equals(verification.getId(), verificationId)
                || !verification.isVerified()) {
            throw error(EmailVerificationError.INVALID_VERIFICATION);
        }
        if (verification.isUsed()) {
            throw error(EmailVerificationError.ALREADY_USED);
        }
        if (verification.isExpired(LocalDateTime.now())) {
            throw error(EmailVerificationError.VERIFICATION_EXPIRED);
        }

        return verification;
    }

    private EmailVerificationException error(EmailVerificationError error) {
        return new EmailVerificationException(error);
    }
}
