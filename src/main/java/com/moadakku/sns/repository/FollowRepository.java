package com.moadakku.sns.repository;

import com.moadakku.sns.entity.Follow;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FollowRepository extends JpaRepository<Follow, Integer> {

    @EntityGraph(attributePaths = "user")
    Optional<Follow> findAllByFollowerId(Integer userId);

    @EntityGraph(attributePaths = "user")
    Optional<Follow> findAllByFollowingId(Integer userId);

    boolean existsByFollowerIdAndFollowingId(Integer meId, Integer targetId);
}
