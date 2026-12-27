package com.moadakku.comment.repository;

import com.moadakku.comment.dto.ReplyCountDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.post.enums.PostStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Integer> {

    @EntityGraph(attributePaths = "user")
    @Query(value = """
          select c from Comment c
          where c.post.id = :postId and c.parent is null
            and (c.status = :active
                 or exists (select r.id from Comment r where r.parent = c and r.status = :active))
          order by c.createdAt asc, c.id asc
          """,
        countQuery = """
          select count(c) from Comment c
          where c.post.id = :postId and c.parent is null
            and (c.status = :active
                 or exists (select r.id from Comment r where r.parent = c and r.status = :active))
          """)
    Page<Comment> findVisibleTopLevelComments(@Param("postId") Integer postId,
                                              @Param("active") CommentStatus active,
                                              Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Page<Comment> findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(
        Integer parentId,
        CommentStatus status,
        Pageable pageable
    );

    // 답글 조회용
    Optional<Comment> findByIdAndPost_Status(Integer id, PostStatus postStatus);

    Optional<Comment> findByIdAndStatusAndPost_Status(
        Integer id,
        CommentStatus commentStatus,
        PostStatus postStatus
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Comment c where c.id = :id")
    Optional<Comment> findByIdForUpdate(@Param("id") Integer id);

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
