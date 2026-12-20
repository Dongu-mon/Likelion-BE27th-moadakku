package com.moadakku.user.repository;

import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.enums.VerificationPurpose;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface EmailVerificationRepository
    extends JpaRepository<EmailVerification, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailVerification>
    findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
        String email,
        VerificationPurpose purpose
    );
}
