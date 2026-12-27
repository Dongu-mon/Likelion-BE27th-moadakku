package com.moadakku.sns.repository;

import com.moadakku.sns.entity.Block;
import com.moadakku.sns.entity.Follow;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BlockRepository extends JpaRepository<Block, Integer> {


    @EntityGraph(attributePaths = "blocked")
    List<Block> findAllByBlockerIdOrderByCreatedAtDesc(Integer blockerId);

    boolean existsByBlockerIdAndBlockedId(Integer meId, Integer targetId);

    // 둘 중 한 명이라도 상대를 차단했으면 true
    @Query("""
        select count(b) > 0 from block b
        where (b.blocker.id = :userId and b.blocked.id = :otherId)
           or (b.blocker.id = :otherId and b.blocked.id = :userId)
        """)
    boolean existsBetween(@Param("userId") Integer userId, @Param("otherId") Integer otherId);

    long countByBlockedId(Integer blockingId);  // 내가 차단한 회원 수

    void deleteByBlockerIdAndBlockedId(Integer meId, Integer targetId);
}
