package com.moadakku.post.repository;

import com.moadakku.post.entity.PostImage;
import com.moadakku.post.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostImageRepository extends JpaRepository<PostImage, Integer> {

    List<PostImage> findAllByPostIdOrderBySortOrderAscIdAsc(Integer postId);

    Optional<PostImage> findFirstByPostIdOrderBySortOrderAscIdAsc(Integer postId);

    List<PostImage> findAllByPostIdInOrderBySortOrderAscIdAsc(List<Integer> postIds);

    void deleteAllByPostId(Integer postId);

    Optional<PostImage> findByIdAndPostId(Integer id, Integer postId);

    // 관리자 작품 사진 검수 목록: 삭제하지 않은 작품의 대표 사진(순서가 가장 앞선 사진)만 최근 작품 순으로
    // 태그는 대표 사진에만 붙는다. aiOnly가 true면 AI 태그가 하나라도 남아 있는 사진만 찾는다
    @EntityGraph(attributePaths = {"post", "post.user"})
    @Query("""
        select pi from post_image pi
        where pi.post.status <> :deleted
          and not exists (
              select 1 from post_image o
              where o.post = pi.post
                and (o.sortOrder < pi.sortOrder or (o.sortOrder = pi.sortOrder and o.id < pi.id)))
          and (:aiOnly = false
               or exists (select 1 from ImageColor ic where ic.postImageId = pi.id and ic.isAi = true)
               or exists (select 1 from ImageTheme it where it.postImageId = pi.id and it.isAi = true))
        order by pi.post.id desc
        """)
    Page<PostImage> findRepresentativeImages(@Param("deleted") PostStatus deleted,
                                             @Param("aiOnly") boolean aiOnly,
                                             Pageable pageable);
}
