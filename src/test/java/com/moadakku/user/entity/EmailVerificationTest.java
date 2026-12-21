
package com.moadakku.user.entity;

import com.moadakku.user.enums.VerificationPurpose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

class EmailVerificationTest {

    private EmailVerification verification;
    private LocalDateTime now;
    private LocalDateTime expiresAt;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.of(2026, 12, 20, 12, 0);
        expiresAt = now.plusMinutes(5);

        verification = new EmailVerification(
            "test@example.com",
            "test-code-hash",
            expiresAt,
            VerificationPurpose.SIGNUP
        );
    }

    @Test
    @DisplayName("이메일 인증정보를 정상적으로 생성한다")
    void createVerification() {
        assertThat(verification.getEmail())
            .isEqualTo("test@example.com");
        assertThat(verification.getCodeHash())
            .isEqualTo("test-code-hash");
        assertThat(verification.getExpiresAt())
            .isEqualTo(expiresAt);
        assertThat(verification.getPurpose())
            .isEqualTo(VerificationPurpose.SIGNUP);
        assertThat(verification.getAttemptCount()).isZero();
        assertThat(verification.isVerified()).isFalse();
        assertThat(verification.isUsed()).isFalse();
    }

    @Test
    @DisplayName("만료시간 이전에는 만료되지 않는다")
    void notExpiredBeforeExpiration() {
        assertThat(verification.isExpired(now)).isFalse();
    }

    @Test
    @DisplayName("만료시간과 동일하면 만료된다")
    void expiredAtExpiration() {
        assertThat(verification.isExpired(expiresAt))
            .isTrue();
    }

    @Test
    @DisplayName("만료시간 이후에는 만료된다")
    void expiredAfterExpiration() {
        assertThat(
            verification.isExpired(expiresAt.plusSeconds(1))
        ).isTrue();
    }

    @Test
    @DisplayName("인증 실패 횟수를 증가시킨다")
    void increaseAttemptCount() {
        verification.increaseAttemptCount();

        assertThat(verification.getAttemptCount())
            .isEqualTo(1);
        assertThat(verification.isAttemptLimitReached())
            .isFalse();
    }

    @Test
    @DisplayName("인증 실패 5회에 도달하면 제한 상태가 된다")
    void reachAttemptLimit() {
        for (int i = 0; i < 5; i++) {
            verification.increaseAttemptCount();
        }

        assertThat(verification.getAttemptCount())
            .isEqualTo(5);
        assertThat(verification.isAttemptLimitReached())
            .isTrue();
    }

    @Test
    @DisplayName("최대 인증 실패 횟수를 초과할 수 없다")
    void exceedAttemptLimit() {
        for (int i = 0; i < 5; i++) {
            verification.increaseAttemptCount();
        }

        assertThatThrownBy(verification::increaseAttemptCount)
            .isInstanceOf(IllegalStateException.class);

        assertThat(verification.getAttemptCount())
            .isEqualTo(5);
    }

    @Test
    @DisplayName("이메일 인증을 성공 처리한다")
    void markVerified() {
        verification.markVerified(now);

        assertThat(verification.isVerified()).isTrue();
        assertThat(verification.getVerifiedAt())
            .isEqualTo(now);
        assertThat(verification.isUsed()).isFalse();

        assertThatThrownBy(() -> verification.markVerified(now))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("만료된 인증정보는 인증할 수 없다")
    void cannotVerifyExpiredCode() {
        assertThatThrownBy(
            () -> verification.markVerified(expiresAt)
        ).isInstanceOf(IllegalStateException.class);

        assertThat(verification.isVerified()).isFalse();
    }

    @Test
    @DisplayName("최대 실패 횟수에 도달하면 인증할 수 없다")
    void cannotVerifyAfterAttemptLimit() {
        for (int i = 0; i < 5; i++) {
            verification.increaseAttemptCount();
        }

        assertThatThrownBy(
            () -> verification.markVerified(now)
        ).isInstanceOf(IllegalStateException.class);

        assertThat(verification.isVerified()).isFalse();
    }

    @Test
    @DisplayName("인증 완료된 정보를 사용 처리한다")
    void markUsed() {
        verification.markVerified(now);

        LocalDateTime usedAt = now.plusMinutes(1);
        verification.markUsed(usedAt);

        assertThat(verification.isUsed()).isTrue();
        assertThat(verification.getUsedAt())
            .isEqualTo(usedAt);
    }

    @Test
    @DisplayName("사용할 수 없는 인증정보는 예외가 발생한다")
    void cannotUseInvalidVerification() {
        // 인증되지 않은 상태
        assertThatThrownBy(() -> verification.markUsed(now))
            .isInstanceOf(IllegalStateException.class);

        verification.markVerified(now);

        // 인증은 성공했지만 유효시간이 만료된 상태
        assertThatThrownBy(
            () -> verification.markUsed(expiresAt)
        ).isInstanceOf(IllegalStateException.class);

        verification.markUsed(now.plusMinutes(1));

        // 이미 사용된 상태
        assertThatThrownBy(
            () -> verification.markUsed(now.plusMinutes(2))
        ).isInstanceOf(IllegalStateException.class);
    }
}
