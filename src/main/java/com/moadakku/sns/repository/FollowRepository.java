package com.moadakku.sns.repository;

import com.moadakku.sns.entity.Follow;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FollowRepository extends JpaRepository<Follow, Integer> {

    @EntityGraph(attributePaths = "following")
    List<Follow> findAllByFollowerId(Integer userId);

    @EntityGraph(attributePaths = "follower")
    List<Follow> findAllByFollowingId(Integer userId);

    //보는사람의 팔로잉 목록을 한 번에 가져옴
    @Query("select f.following.id from follow f where f.follower.id = :viewerId")
    List<Integer> findFollowingIds(@Param("viewerId") Integer viewerId);

    boolean existsByFollowerIdAndFollowingId(Integer meId, Integer targetId);

    Optional<Follow> findByFollowerIdAndFollowingId(Integer meId, Integer targetId);

    long countByFollowingId(Integer followingId);  // 나를 팔로우하는 사람 수
    long countByFollowerId(Integer followerId);    // 내가 팔로우하는 사람 수


}
