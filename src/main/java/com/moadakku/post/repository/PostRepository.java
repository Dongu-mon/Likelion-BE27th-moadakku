package com.moadakku.post.repository;

import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Integer> {

    // TODO: 회원(User) 엔티티 연결 후 findByUserId로 복구
    // Optional<Post> findByAuthorId(Integer authorId);

    //탈퇴회원, 차단회원 조건 추가 필요
    Page<Post> findAllByStatus(PostStatus status, Pageable pageable);

    Optional<Post> findByIdAndStatus(Integer postId, PostStatus status);
}
