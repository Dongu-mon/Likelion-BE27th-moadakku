package com.moadakku.comment.repository;

import com.moadakku.comment.dto.ReplyCountDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.post.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    // 원 댓글 삭제 시 대댓글도 DELETED 상태로 함께 UPDATE
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Comment c set c.status = :deleted where c.parent.id = :parentId and c.status = :active")
    int deleteRepliesByParentId(@Param("parentId") Integer parentId,
                                @Param("active") CommentStatus active,
                                @Param("deleted") CommentStatus deleted);

    /** 작품 하나의 댓글 수 (대댓글 포함, 삭제/숨김 제외) - 상세 화면용 */
    long countByPost_IdAndStatus(Integer postId, CommentStatus status);

    /** 피드에서 작품마다 따로 세지 않도록 한 번에 묶어서 조회 (N+1 방지) */
    @Query("select c.post.id as postId, count(c) as cnt "
        + "from Comment c "
        + "where c.post.id in :postIds and c.status = :status "
        + "group by c.post.id")
    List<CommentCount> countByPostIds(@Param("postIds") List<Integer> postIds,
                                      @Param("status") CommentStatus status);

    interface CommentCount {
        Integer getPostId();
        long getCnt();
    }

    /** 작품 삭제 시 FK 오류가 나지 않도록 댓글을 먼저 지운다. 대댓글(자식) -> 댓글(부모) 순서로 두 번 호출한다. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Comment c where c.post.id = :postId and c.parent is not null")
    void deleteRepliesByPostId(@Param("postId") Integer postId);

    @Modifying(flushAutomatically = true)
    @Query("delete from Comment c where c.post.id = :postId")
    void deleteAllByPostIdBulk(@Param("postId") Integer postId);

}
