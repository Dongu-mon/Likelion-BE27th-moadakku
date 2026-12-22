package com.moadakku.comment.repository;

import com.moadakku.comment.dto.ReplyCountDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.post.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Integer> {
    @EntityGraph(attributePaths = "user")
    Page<Comment> findAllByPost_IdAndParentIsNullAndStatusOrderByCreatedAtAscIdAsc(
        Integer postId,
        CommentStatus status,
        Pageable pageable
    );

    @EntityGraph(attributePaths = "user")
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

    @Query(value = """
                    SELECT new com.moadakku.comment.dto.ReplyCountDto(c.parent.id, COUNT(c))
                    FROM Comment c
                    WHERE c.parent.id IN :parentIds
                    AND c.status = :status
                    GROUP BY c.parent.id
                   """)
    List<ReplyCountDto> countRepliesByParentIds(
        List<Integer> parentIds,
        CommentStatus status
    );
}
