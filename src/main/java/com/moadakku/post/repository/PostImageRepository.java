package com.moadakku.post.repository;

import com.moadakku.post.entity.PostImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PostImageRepository extends JpaRepository<PostImage, Long> {

    List<PostImage> findAllByPostIdOrderBySortOrderAscIdAsc(Long postId);

    Optional<PostImage> findFirstByPostIdOrderBySortOrderAscIdAsc(Long postId);

    void deleteAllByPostId(Long postId);
}
