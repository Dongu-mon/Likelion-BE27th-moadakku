package com.moadakku.sns.repository;

import com.moadakku.post.enums.PostStatus;
import com.moadakku.sns.entity.PostScrap;
import com.moadakku.user.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostScrapRepository extends JpaRepository<PostScrap, Integer> {

    boolean existsByPostIdAndUserId(Integer postId, Integer userId);

    Optional<PostScrap> findByPostIdAndUserId(Integer postId, Integer userId);

    int countByPostId(Integer postId);

    void deleteByPostIdAndUserId(Integer postId, Integer userId);

    List<PostScrap> findAllByPostIdOrderByCreatedAtDesc(Integer postId);

    // 목록에 보이는 작품 중 내가 스크랩한 작품 id 를 한 번에 조회
    @Query("select s.post.id from post_scrap s where s.user.id = :userId and s.post.id in :postIds")
    List<Integer> findScrappedPostIds(@Param("userId") Integer userId, @Param("postIds") List<Integer> postIds);

    // 내 스크랩 목록. 차단한 사이인 회원의 작품은 뺀다
    @EntityGraph(attributePaths = "post.user")
    @Query(value = """
        select s from post_scrap s
        where s.user.id = :userId
          and s.post.status = :status
          and s.post.user.status = :userStatus
          and not exists (
              select 1 from block b
              where (b.blocker.id = :userId and b.blocked.id = s.post.user.id)
                 or (b.blocker.id = s.post.user.id and b.blocked.id = :userId))
        order by s.createdAt desc, s.id desc
        """,
        countQuery = """
        select count(s) from post_scrap s
        where s.user.id = :userId
          and s.post.status = :status
          and s.post.user.status = :userStatus
          and not exists (
              select 1 from block b
              where (b.blocker.id = :userId and b.blocked.id = s.post.user.id)
                 or (b.blocker.id = s.post.user.id and b.blocked.id = :userId))
        """)
    Page<PostScrap> findMyScraps(@Param("userId") Integer userId,
                                 @Param("status") PostStatus status,
                                 @Param("userStatus") UserStatus userStatus,
                                 Pageable pageable);
}
