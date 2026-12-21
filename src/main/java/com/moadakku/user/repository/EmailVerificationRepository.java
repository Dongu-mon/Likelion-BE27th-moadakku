package com.moadakku.user.repository;

import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.enums.VerificationPurpose;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

import java.util.Optional;

public interface EmailVerificationRepository
    extends JpaRepository<EmailVerification, Integer> {

    @Modifying(flushAutomatically = true)
    @Query("""
        update EmailVerification v set v.expiresAt = :now
        where v.email = :email and v.purpose = :purpose
            and v.verifiedAt is null and v.expiresAt > :now
        """)
    int expirePendingCodes(
        @Param("email") String email,
        @Param("purpose") VerificationPurpose purpose,
        @Param("now") LocalDateTime now
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailVerification>
    findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
        String email,
        VerificationPurpose purpose
    );
}
