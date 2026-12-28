package com.moadakku.post.repository;

import com.moadakku.post.dto.ImageTagNameDto;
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

    // 피드: 여러 사진의 색상 이름을 한 번에 조회. 사진마다 대표 색상(MAIN)이 먼저 온다
    @Query("""
              SELECT new com.moadakku.post.dto.ImageTagNameDto(ic.postImageId, c.name)
              FROM ImageColor ic JOIN Color c ON c.id = ic.colorId
              WHERE ic.postImageId IN :postImageIds
              ORDER BY ic.colorType, ic.colorRatio DESC, ic.id
              """)
    List<ImageTagNameDto> findColorNames(@Param("postImageIds") List<Integer> postImageIds);

    // 관리자 검수: 바꾸기 전 출처(AI 여부)를 알기 위해 사진의 색상을 그대로 가져온다
    List<ImageColor> findAllByPostImageId(Integer postImageId);

    // 전체 교체용. 바로 DELETE 쿼리 실행
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ImageColor ic WHERE ic.postImageId = :postImageId")
    void deleteAllByPostImageIdInBulk(@Param("postImageId") Integer postImageId);
}
