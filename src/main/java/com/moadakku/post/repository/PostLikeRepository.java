package com.moadakku.post.repository;

import com.moadakku.post.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostLikeRepository extends JpaRepository<PostLike, Integer> {

    boolean existsByPostIdAndUserId(Integer postId, Integer userId);

    Optional<PostLike> findByPostIdAndUserId(Integer postId, Integer userId);

    int countByPostId(Integer postId);

    void deleteByPostIdAndUserId(Integer postId, Integer userId);

    // 작품 삭제 시 좋아요를 먼저 지워 FK 오류를 막는다.
    @Modifying(flushAutomatically = true)
    @Query("delete from post_like pl where pl.post.id = :postId")
    void deleteAllByPostId(@Param("postId") Integer postId);

    @Query("select pl.post.id as postId, count(pl) as cnt "
        + "from post_like pl where pl.post.id in :postIds group by pl.post.id")
    List<LikeCount> countByPostIds(@Param("postIds") List<Integer> postIds);

    // 로그인한 사람이 이 중 어떤 작품에 좋아요를 눌렀는지 한 번에 조회
    @Query("select pl.post.id from post_like pl where pl.user.id = :userId and pl.post.id in :postIds")
    List<Integer> findLikedPostIds(@Param("userId") Integer userId, @Param("postIds") List<Integer> postIds);

    interface LikeCount {
        Integer getPostId();
        long getCnt();
    }
}
