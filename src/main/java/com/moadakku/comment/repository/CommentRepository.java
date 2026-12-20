package com.moadakku.comment.repository;

import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;


public interface CommentRepository extends JpaRepository<Comment, Integer> {
    Page<Comment> findAllByPost_IdAndParentIsNullAndStatusOrderByCreatedAtAscIdAsc(Integer postId, CommentStatus status, Pageable pageable);

    Page<Comment> findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(Integer parentId, CommentStatus status, Pageable pageable);

    int countByParent_IdAndStatus(Integer parentId, CommentStatus status);
}
