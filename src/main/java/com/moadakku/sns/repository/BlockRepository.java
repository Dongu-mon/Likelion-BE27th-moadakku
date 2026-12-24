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

    @EntityGraph(attributePaths = "blocker")
    List<Block> findAllByBlockerId(Integer userId);

    @EntityGraph(attributePaths = "blocked")
    List<Block> findAllByBlockedId(Integer userId);

    boolean existsByBlockerIdAndBlockedId(Integer meId, Integer targetId);

    long countByBlockedId(Integer blockingId);  // 나를 팔로우하는 사람 수


    void deleteByBlockerIdAndBlockedId(Integer meId, Integer targetId);
}
