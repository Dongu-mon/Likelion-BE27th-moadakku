package com.moadakku.product.repository;

import com.moadakku.product.dto.ProductColorTagDto;
import com.moadakku.product.dto.ProductTagNameDto;
import com.moadakku.product.entity.ProductColor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductColorRepository extends JpaRepository<ProductColor, Integer> {

    // 문구 하나에 붙은 색상 조회
    List<ProductColor> findAllByProductId(Integer productId);

    // 여러 상품의 색상 이름을 한 번에 가져오기
    // 대표색(MAIN)이 먼저 오도록 정렬
    @Query("""
          SELECT new com.moadakku.product.dto.ProductTagNameDto(pc.productId, c.name)
          FROM ProductColor pc JOIN Color c ON c.id = pc.colorId
          WHERE pc.productId IN :productIds
          ORDER BY pc.productId, pc.productColorType, pc.colorRatio DESC
          """)
    List<ProductTagNameDto> findColorNames(@Param("productIds") List<Integer> productIds);

    // ProductColorRepository
    @Query("""
            SELECT new com.moadakku.product.dto.ProductColorTagDto(
                pc.colorId, c.name, pc.productColorType, pc.colorRatio, pc.isAi)
            FROM ProductColor pc JOIN Color c ON c.id = pc.colorId
            WHERE pc.productId = :productId
            ORDER BY pc.productColorType, pc.colorRatio DESC
            """)
    List<ProductColorTagDto> findColorTags(@Param("productId") Integer productId);

    // 전체 교체용. 바로 DELETE 쿼리 실행
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ProductColor pc WHERE pc.productId = :productId")
    void deleteAllByProductIdInBulk(@Param("productId") Integer productId);
}
