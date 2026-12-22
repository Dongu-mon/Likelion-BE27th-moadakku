package com.moadakku.user.repository;

import com.moadakku.user.entity.PersistentLoginToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PersistentLoginTokenRepository extends JpaRepository<PersistentLoginToken, Integer> {

    @EntityGraph(attributePaths = "user")
    Optional<PersistentLoginToken> findByTokenHash(String tokenHash);

    boolean existsByTokenHashAndUser_IdAndExpiresAtAfter(
        String tokenHash, Integer userId, LocalDateTime now
    );

    @Modifying
    @Query("delete from PersistentLoginToken t where t.tokenHash = :hash")
    int deleteByTokenHash(@Param("hash") String hash);

    @Modifying
    @Query("delete from PersistentLoginToken t where t.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Integer userId);

    @Modifying
    @Query("delete from PersistentLoginToken t where t.user.id = :userId and t.expiresAt <= :now")
    int deleteExpiredByUserId(
        @Param("userId") Integer userId,
        @Param("now") LocalDateTime now
    );
}
