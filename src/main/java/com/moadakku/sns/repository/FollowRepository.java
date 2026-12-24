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

    Optional<Follow> findByFollowerIdAndFollowingId(Integer meId, Integer targetId);

    long countByFollowingId(Integer followingId);  // 나를 팔로우하는 사람 수
    long countByFollowerId(Integer followerId);    // 내가 팔로우하는 사람 수

}
