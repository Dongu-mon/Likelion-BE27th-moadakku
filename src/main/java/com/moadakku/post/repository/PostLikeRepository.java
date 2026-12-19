package com.moadakku.post.repository;

import com.moadakku.post.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostLikeRepository extends JpaRepository<PostLike, Integer> {

    // TODO: 회원(User) 엔티티 연결 후 user 관련 메서드 복구
    // boolean existsByPostIdAndUserId(Integer postId, Integer userId);

    // Optional<PostLike> findByPostIdAndUserId(Integer postId, Integer userId);

    int countByPostId(Integer postId);

    // void deleteByPostIdAndUserId(Integer postId, Integer userId);
}
