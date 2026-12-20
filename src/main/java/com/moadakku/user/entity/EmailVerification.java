
package com.moadakku.user.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.user.enums.VerificationPurpose;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "email_verification")
public class EmailVerification extends BaseEntity {

    private static final int MAX_ATTEMPT_COUNT = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(name = "code_hash", nullable = false, length = 60)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VerificationPurpose purpose;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    public EmailVerification(String email, String codeHash,
                             LocalDateTime expiresAt,
                             VerificationPurpose purpose) {
        this.email = email;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.purpose = purpose;
        this.requestedAt = LocalDateTime.now();
    }

    // 인증 유효시간 만료 여부
    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    // 인증 성공 여부
    public boolean isVerified() {
        return verifiedAt != null;
    }

    // 인증 사용 완료 여부
    public boolean isUsed() {
        return usedAt != null;
    }

    // 최대 인증 실패 횟수 도달 여부
    public boolean isAttemptLimitReached() {
        return attemptCount >= MAX_ATTEMPT_COUNT;
    }

    // 인증 실패 횟수 증가
    public void increaseAttemptCount() {
        if (isAttemptLimitReached()) {
            throw new IllegalStateException(
                "최대 인증 시도 횟수를 초과했습니다."
            );
        }

        attemptCount++;
    }

    // 인증 성공 처리
    public void markVerified(LocalDateTime now) {
        if (isExpired(now) || isVerified()
            || isUsed() || isAttemptLimitReached()) {
            throw new IllegalStateException(
                "인증할 수 없는 상태입니다."
            );
        }

        this.verifiedAt = now;
    }

    // 인증 사용 완료 처리
    public void markUsed(LocalDateTime now) {
        if (!isVerified() || isUsed() || isExpired(now)) {
            throw new IllegalStateException(
                "사용할 수 없는 인증정보입니다."
            );
        }

        this.usedAt = now;
    }
}
