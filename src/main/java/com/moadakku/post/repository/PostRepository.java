package com.moadakku.post.repository;

import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.user.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Integer> {

    @EntityGraph(attributePaths = "user")
    Optional<Post> findByIdAndUserId(Integer id, Integer userId);

    @EntityGraph(attributePaths = "user")
    Page<Post> findAllByUserIdAndStatus(Integer userId, PostStatus status, Pageable pageable);

    // 작성자 상태까지 확인해 탈퇴·정지 회원의 작품은 조회하지 않는다. 차단회원 조건 추가 필요
    Page<Post> findAllByStatusAndUser_Status(PostStatus status, UserStatus userStatus, Pageable pageable);

    Optional<Post> findByIdAndStatusAndUser_Status(Integer postId, PostStatus status, UserStatus userStatus);

    long countByUserIdAndStatus(Integer userId, PostStatus status);

    // 관리자 대시보드: 특정 상태가 아닌 게시글 수
    long countByStatusNot(PostStatus status);

    // 팔로잉 피드: 내가 팔로우한 회원의 ACTIVE 작품만
    @EntityGraph(attributePaths = "user")
    @Query(value = """
        select p from Post p
        where p.status = :status
          and p.user.status = :userStatus
          and p.user.id in (
              select f.following.id from follow f
              where f.follower.id = :viewerId)
        """,
        countQuery = """
        select count(p) from Post p
        where p.status = :status
          and p.user.status = :userStatus
          and p.user.id in (
              select f.following.id from follow f
              where f.follower.id = :viewerId)
        """)
    Page<Post> findFollowingFeed(@Param("status") PostStatus status,
                                 @Param("userStatus") UserStatus userStatus,
                                 @Param("viewerId") Integer viewerId,
                                 Pageable pageable);

    // 홈 피드: 작품과 작성자가 모두 ACTIVE 이고, 내가 차단한 회원의 작품은 제외
    @EntityGraph(attributePaths = "user")
    @Query(value = """
        select p from Post p
        where p.status = :status
          and p.user.status = :userStatus
          and not exists (
              select 1 from block b
              where b.blocker.id = :viewerId
                and b.blocked.id = p.user.id)
          and not exists (
             select 1 from block b2
             where b2.blocker.id = p.user.id and b2.blocked.id = :viewerId)
        """,
        countQuery = """
        select count(p) from Post p
        where p.status = :status
          and p.user.status = :userStatus
          and not exists (
              select 1 from block b
              where b.blocker.id = :viewerId
                and b.blocked.id = p.user.id)
          and not exists (
                  select 1 from block b2
                  where b2.blocker.id = p.user.id and b2.blocked.id = :viewerId)
        """)


    Page<Post> findFeed(@Param("status") PostStatus status,
                        @Param("userStatus") UserStatus userStatus,
                        @Param("viewerId") Integer viewerId,
                        Pageable pageable);
}
