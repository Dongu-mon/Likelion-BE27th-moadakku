package com.moadakku.post.repository;

import com.moadakku.post.entity.PostImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PostImageRepository extends JpaRepository<PostImage, Integer> {

    List<PostImage> findAllByPostIdOrderBySortOrderAscIdAsc(Integer postId);

    Optional<PostImage> findFirstByPostIdOrderBySortOrderAscIdAsc(Integer postId);

    List<PostImage> findAllByPostIdInOrderBySortOrderAscIdAsc(List<Integer> postIds);

    void deleteAllByPostId(Integer postId);

    Optional<PostImage> findByIdAndPostId(Integer id, Integer postId);
}
