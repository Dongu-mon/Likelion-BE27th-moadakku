package com.moadakku.post.repository;

import com.moadakku.post.domain.Post;
import com.moadakku.post.domain.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    Optional<Post> findByAuthorId(Long authorId);

    //탈퇴회원, 차단회원 조건 추가 필요
    Page<Post> findAllByStatus(PostStatus status, Pageable pageable);

    Optional<Post> findByIdAndStatus(Long postId, PostStatus status);
}
