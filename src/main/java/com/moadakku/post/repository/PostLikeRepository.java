package com.moadakku.post.repository;

import com.moadakku.post.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostLikeRepository extends JpaRepository<PostLike, Integer> {

    boolean existsByPostIdAndUserId(Integer postId, Integer userId);

    Optional<PostLike> findByPostIdAndUserId(Integer postId, Integer userId);

    int countByPostId(Integer postId);

    void deleteByPostIdAndUserId(Integer postId, Integer userId);
}
