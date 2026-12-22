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

    //작품 삭제 시 좋아요를 먼저 지움
    @Modifying(flushAutomatically = true)
    @Query("delete from post_like pl where pl.post.id = :postId")
    void deleteAllByPostId(@Param("postId") Integer postId);

    // 작품별 좋아요 수 한 번에 조회
    @Query("select pl.post.id as postId, count(pl) as cnt "
        + "from post_like pl where pl.post.id in :postIds group by pl.post.id")
    List<LikeCount> countByPostIds(@Param("postIds") List<Integer> postIds);

    interface LikeCount {
        Integer getPostId();
        long getCnt();
    }
}
