package com.moadakku.reco.repository;

import com.moadakku.post.entity.PostImage;
import com.moadakku.reco.dto.ReferenceCandidate;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

// 참고 작품 후보 조회. 내 작품, 탈퇴·정지 회원의 작품, 삭제·숨김 작품, 나와 차단 관계인 회원의 작품은 처음부터 뺀다 (FUNC-ART-015)
public interface ReferencePostRepository extends Repository<PostImage, Integer> {

    @Query("""
        SELECT new com.moadakku.reco.dto.ReferenceCandidate(pi.id, p.id, pi.imageUrl, p.content)
        FROM post_image pi
        JOIN pi.post p
        WHERE p.status = com.moadakku.post.enums.PostStatus.ACTIVE
          AND pi.sortOrder = 0
          AND p.user.id <> :userId
          AND p.user.status = com.moadakku.user.enums.UserStatus.ACTIVE
          AND NOT EXISTS (
              SELECT 1 FROM block b
              WHERE (b.blocker.id = :userId AND b.blocked.id = p.user.id)
                 OR (b.blocker.id = p.user.id AND b.blocked.id = :userId))
        ORDER BY p.id DESC
        """)
    List<ReferenceCandidate> findCandidates(@Param("userId") Integer userId, Pageable pageable);

    // 작품별 좋아요 수: [postId, 개수]
    @Query("""
        SELECT pl.post.id, COUNT(pl)
        FROM post_like pl
        WHERE pl.post.id IN :postIds
        GROUP BY pl.post.id
        """)
    List<Object[]> countLikes(@Param("postIds") Collection<Integer> postIds);
}
