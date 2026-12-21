package com.moadakku.comment.repository;

import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.post.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Integer> {
    Page<Comment> findAllByPost_IdAndParentIsNullAndStatusOrderByCreatedAtAscIdAsc(
        Integer postId,
        CommentStatus status,
        Pageable pageable
    );

    Page<Comment> findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(
        Integer parentId,
        CommentStatus status,
        Pageable pageable
    );

    Optional<Comment> findByIdAndStatusAndPost_Status(
        Integer id,
        CommentStatus commentStatus,
        PostStatus postStatus
    );

    int countByParent_IdAndStatus(Integer parentId, CommentStatus status);
}
