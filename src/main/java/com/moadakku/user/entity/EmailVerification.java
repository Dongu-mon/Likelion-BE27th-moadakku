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
    }
}
