package com.moadakku.post.repository;

import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Integer> {

    @EntityGraph(attributePaths = "user")
    Optional<Post> findByIdAndUserId(Integer id, Integer userId);

    @EntityGraph(attributePaths = "user")
    Page<Post> findAllByUserIdAndStatus(Integer userId, PostStatus status, Pageable pageable);
    //탈퇴회원, 차단회원 조건 추가 필요
    Page<Post> findAllByStatus(PostStatus status, Pageable pageable);

    Optional<Post> findByIdAndStatus(Integer postId, PostStatus status);

    long countByUserIdAndStatus(Integer userId, PostStatus status);

    // 관리자 대시보드: 특정 상태가 아닌 게시글 수
    long countByStatusNot(PostStatus status);
}
