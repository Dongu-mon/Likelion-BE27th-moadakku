package com.moadakku.product.repository;

import com.moadakku.product.dto.ProductTagNameDto;
import com.moadakku.product.dto.ProductThemeTagDto;
import com.moadakku.product.entity.ProductTheme;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductThemeRepository extends JpaRepository<ProductTheme, Integer> {

    // 문구 하나에 붙은 테마 조회
    List<ProductTheme> findAllByProductId(Integer productId);


    // 여러 상품의 테마 이름을 한 번에 가져오기
    @Query("""
          SELECT new com.moadakku.product.dto.ProductTagNameDto(pt.productId, t.name)
          FROM ProductTheme pt JOIN Theme t ON t.id = pt.themeId
          WHERE pt.productId IN :productIds
          """)
    List<ProductTagNameDto> findThemeNames(@Param("productIds") List<Integer> productIds);

    @Query("""
            SELECT new com.moadakku.product.dto.ProductThemeTagDto(pt.themeId, t.name, pt.isAi)
            FROM ProductTheme pt JOIN Theme t ON t.id = pt.themeId
            WHERE pt.productId = :productId
            """)
    List<ProductThemeTagDto> findThemeTags(@Param("productId") Integer productId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ProductTheme pt WHERE pt.productId = :productId")
    void deleteAllByProductIdInBulk(@Param("productId") Integer productId);

}
