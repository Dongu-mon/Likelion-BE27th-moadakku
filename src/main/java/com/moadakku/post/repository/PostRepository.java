package com.moadakku.post.repository;

import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.user.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Integer> {

    // 대표 사진 태그를 지우고 다시 넣는 작업(작품 수정, 관리자 사진 검수)을 한 줄로 세울 때 쓴다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Post p where p.id = :id")
    Optional<Post> findByIdForUpdate(@Param("id") Integer id);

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
    String SEARCH_CONDITION = """
          and (:keyword is null
               or p.content like concat('%', :keyword, '%')
               or exists (select 1 from post_image pi join ImageColor ic on ic.postImageId = pi.id
                          join Color c on c.id = ic.colorId
                          where pi.post = p and c.name like concat('%', :keyword, '%'))
               or exists (select 1 from post_image pi join ImageTheme it on it.postImageId = pi.id
                          join Theme t on t.id = it.themeId
                          where pi.post = p and t.name like concat('%', :keyword, '%')))
          and (:colorId is null
               or exists (select 1 from post_image pi join ImageColor ic on ic.postImageId = pi.id
                          where pi.post = p and ic.colorId = :colorId))
          and (:themeId is null
               or exists (select 1 from post_image pi join ImageTheme it on it.postImageId = pi.id
                          where pi.post = p and it.themeId = :themeId))
        """;

    @EntityGraph(attributePaths = "user")
    @Query("""
          select p from Post p
          where p.status = :status
            and p.user.status = :userStatus
            and p.user.id in (
                select f.following.id from follow f
                where f.follower.id = :viewerId)
            and not exists (
                select 1 from block b
                where b.blocker.id = :viewerId
                  and b.blocked.id = p.user.id)
            and not exists (
                select 1 from block b2
                where b2.blocker.id = p.user.id and b2.blocked.id = :viewerId)
          """ + SEARCH_CONDITION)
    Page<Post> findFollowingFeed(@Param("status") PostStatus status,
                                 @Param("userStatus") UserStatus userStatus,
                                 @Param("viewerId") Integer viewerId,
                                 @Param("keyword") String keyword,
                                 @Param("colorId") Integer colorId,
                                 @Param("themeId") Integer themeId,
                                 Pageable pageable);

    // 홈 피드: 작품과 작성자가 모두 ACTIVE 이고, 내가 차단한 회원의 작품은 제외
    @EntityGraph(attributePaths = "user")
    @Query("""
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
          """ + SEARCH_CONDITION)
    Page<Post> findFeed(@Param("status") PostStatus status,
                        @Param("userStatus") UserStatus userStatus,
                        @Param("viewerId") Integer viewerId,
                        @Param("keyword") String keyword,
                        @Param("colorId") Integer colorId,
                        @Param("themeId") Integer themeId,
                        Pageable pageable);
}
