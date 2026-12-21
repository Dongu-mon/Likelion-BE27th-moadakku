package com.moadakku.user.repository;

import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.enums.VerificationPurpose;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class EmailVerificationRepositoryTest {

    private final EmailVerificationRepository repository;
    private final EntityManager entityManager;

    @Autowired
    EmailVerificationRepositoryTest(
        EmailVerificationRepository repository,
        EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    @Test
    void findLatestVerificationByEmailAndPurpose() {
        String email = UUID.randomUUID() + "@example.com";

        String codeHash = new BCryptPasswordEncoder()
            .encode("123456");

        repository.saveAndFlush(new EmailVerification(
            email,
            codeHash,
            LocalDateTime.now().plusMinutes(5),
            VerificationPurpose.SIGNUP
        ));

        EmailVerification latest = repository.saveAndFlush(
            new EmailVerification(
                email,
                codeHash,
                LocalDateTime.now().plusMinutes(5),
                VerificationPurpose.SIGNUP
            )
        );

        repository.saveAndFlush(new EmailVerification(
            email,
            codeHash,
            LocalDateTime.now().plusMinutes(5),
            VerificationPurpose.RESET_PASSWORD
        ));

        Integer latestId = latest.getId();

        entityManager.clear();

        EmailVerification found = repository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                email,
                VerificationPurpose.SIGNUP
            )
            .orElseThrow();

        assertEquals(latestId, found.getId());
        assertEquals(email, found.getEmail());
        assertEquals(codeHash, found.getCodeHash());
        assertEquals(VerificationPurpose.SIGNUP, found.getPurpose());
        assertEquals(0, found.getAttemptCount());

        assertNull(found.getVerifiedAt());
        assertNull(found.getUsedAt());

        assertNotNull(found.getExpiresAt());
        assertNotNull(found.getCreatedAt());
        assertNotNull(found.getUpdatedAt());
    }
    @Test
    void expirePendingCodesPreservesVerifiedCodes() {
        String email = UUID.randomUUID() + "@example.com";
        String hash = new BCryptPasswordEncoder().encode("123456");
        LocalDateTime now = LocalDateTime.now().withNano(0);

        EmailVerification pending = repository.saveAndFlush(new EmailVerification(
            email, hash, now.plusMinutes(5), VerificationPurpose.SIGNUP
        ));
        EmailVerification verified = new EmailVerification(
            email, hash, now.plusMinutes(5), VerificationPurpose.SIGNUP
        );
        verified.markVerified(now);
        repository.saveAndFlush(verified);

        assertEquals(1, repository.expirePendingCodes(email, VerificationPurpose.SIGNUP, now));
        Integer pendingId = pending.getId();
        Integer verifiedId = verified.getId();
        entityManager.clear();

        assertTrue(repository.findById(pendingId).orElseThrow().isExpired(now));
        assertFalse(repository.findById(verifiedId).orElseThrow().isExpired(now));
    }
}
