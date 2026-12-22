package com.moadakku.user.service;

import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.dto.AccountRecoveryRequestDto.*;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.EmailVerificationError;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.EmailVerificationException;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class AccountRecoveryIntegrationTest {

    @Autowired private AccountRecoveryService service;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailVerificationRepository verificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PersistentLoginTokenService persistentLoginTokenService;

    @Test
    void findIdConsumesVerificationOnlyOnce() {
        User user = createUser();
        EmailVerification code = createCode(user, VerificationPurpose.FIND_ID);
        var request = new FindIdVerifyRequest(user.getEmail(), code.getId(), "123456");

        assertThat(service.verifyLoginId(request).loginId()).isEqualTo(user.getLoginId());
        assertThat(code.isUsed()).isTrue();

        assertThatThrownBy(() -> service.verifyLoginId(request))
            .isInstanceOf(EmailVerificationException.class)
            .hasMessage(EmailVerificationError.ALREADY_USED.name());
    }

    @Test
    void resetRequiresVerificationGrantAndMatchingAccount() {
        User user = createUser();
        EmailVerification code = createCode(user, VerificationPurpose.RESET_PASSWORD);
        var request = new PasswordResetConfirmRequest(
            user.getLoginId(), user.getEmail(), code.getId(), "NewPass123!", "NewPass123!"
        );

        assertThatThrownBy(() -> service.confirmPasswordReset(request, null))
            .isInstanceOf(EmailVerificationException.class)
            .hasMessage(EmailVerificationError.INVALID_VERIFICATION.name());
        assertThat(passwordEncoder.matches("OldPass123!", user.getPasswordHash())).isTrue();
        assertThat(code.isUsed()).isFalse();
    }

    @Test
    void resetChangesPasswordConsumesCodeAndRevokesPersistentLoginToken() {
        User user = createUser();
        MockHttpServletRequest login = new MockHttpServletRequest();
        persistentLoginTokenService.startLogin(login, new MockHttpServletResponse(), user.getId(), true);

        EmailVerification code = createCode(user, VerificationPurpose.RESET_PASSWORD);
        var grant = service.verifyPasswordReset(new PasswordResetVerifyRequest(
            user.getLoginId(), user.getEmail(), code.getId(), "123456"
        ));
        assertThat(code.isVerified()).isTrue();
        assertThat(code.isUsed()).isFalse();

        service.confirmPasswordReset(new PasswordResetConfirmRequest(
            user.getLoginId(), user.getEmail(), code.getId(), "NewPass123!", "NewPass123!"
        ), grant);

        assertThat(passwordEncoder.matches("NewPass123!", user.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("OldPass123!", user.getPasswordHash())).isFalse();
        assertThat(code.isUsed()).isTrue();
        assertThat(persistentLoginTokenService.isSessionTokenValid(login.getSession(), user.getId()))
            .isFalse();
    }

    @Test
    void invalidCodeCountsAsFailedAttempt() {
        User user = createUser();
        EmailVerification code = createCode(user, VerificationPurpose.FIND_ID);

        assertThatThrownBy(() -> service.verifyLoginId(new FindIdVerifyRequest(
            user.getEmail(), code.getId(), "000000"
        ))).isInstanceOf(EmailVerificationException.class)
           .hasMessage(EmailVerificationError.INVALID_CODE.name());

        assertThat(code.getAttemptCount()).isEqualTo(1);
        assertThat(code.isUsed()).isFalse();
    }

    private User createUser() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(new User(
            "t" + suffix, passwordEncoder.encode("OldPass123!"), suffix + "@example.com",
            "t" + suffix, SignupType.NORMAL
        ));
    }

    private EmailVerification createCode(User user, VerificationPurpose purpose) {
        return verificationRepository.saveAndFlush(new EmailVerification(
            user.getEmail(), passwordEncoder.encode("123456"),
            LocalDateTime.now().plusMinutes(5), purpose
        ));
    }
}
