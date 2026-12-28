package com.moadakku.post.repository;

import com.moadakku.post.entity.ImageColor;
import com.moadakku.product.dto.ProductColorTagDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ImageColorRepository extends JpaRepository<ImageColor, Integer> {

    // 사진 하나에 붙은 색상 조회. 대표 색상(MAIN)이 먼저 오고 나머지는 비율이 큰 순서다
    @Query("""
            SELECT new com.moadakku.product.dto.ProductColorTagDto(
                ic.colorId, c.name, ic.colorType, ic.colorRatio, ic.isAi)
            FROM ImageColor ic JOIN Color c ON c.id = ic.colorId
            WHERE ic.postImageId = :postImageId
            ORDER BY ic.colorType, ic.colorRatio DESC, ic.id
            """)
    List<ProductColorTagDto> findColorTags(@Param("postImageId") Integer postImageId);

    // 전체 교체용. 바로 DELETE 쿼리 실행
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ImageColor ic WHERE ic.postImageId = :postImageId")
    void deleteAllByPostImageIdInBulk(@Param("postImageId") Integer postImageId);
}
