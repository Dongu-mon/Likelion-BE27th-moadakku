package com.moadakku.user.repository;

import com.moadakku.user.entity.RememberMeToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RememberMeTokenRepository extends JpaRepository<RememberMeToken, Integer> {

    @EntityGraph(attributePaths = "user")
    Optional<RememberMeToken> findByTokenHash(String tokenHash);

    boolean existsByTokenHashAndUser_IdAndExpiresAtAfter(
        String tokenHash, Integer userId, LocalDateTime now
    );

    @Modifying
    @Query("delete from RememberMeToken t where t.tokenHash = :hash")
    int deleteByTokenHash(@Param("hash") String hash);

    @Modifying
    @Query("delete from RememberMeToken t where t.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Integer userId);

    @Modifying
    @Query("delete from RememberMeToken t where t.user.id = :userId and t.expiresAt <= :now")
    int deleteExpiredByUserId(
        @Param("userId") Integer userId,
        @Param("now") LocalDateTime now
    );
}
