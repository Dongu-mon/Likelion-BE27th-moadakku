package com.moadakku.product.repository;

import com.moadakku.product.dto.ProductResponseDto;
import com.moadakku.product.entity.Product;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.ProductSource;
import com.moadakku.product.enums.ProductStatus;
import com.moadakku.product.enums.UserProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Integer> {

    // 전체 문구 검색. userId는 내 문구함 상태를 함께 가져올 때 쓴다
    // userProductStatus, category, colorId, themeId는 null이면 조건에서 빠진다
    // available이 true면 등록 가능한 문구(내 문구함에 없거나 소진·삭제한 문구)만 찾는다
    @Query("""
        SELECT new com.moadakku.product.dto.ProductResponseDto(
            p.id, p.name, p.artistName, p.category, p.imageUrl, up.status)
        FROM Product p
        LEFT JOIN UserProduct up ON up.productId = p.id AND up.userId = :userId
        WHERE p.status = :status
          AND p.source <> :excludedSource
          AND (:available = FALSE OR up.status IS NULL OR up.status IN (EXHAUSTED, DELETED))
          AND (:userProductStatus IS NULL OR up.status = :userProductStatus)
          AND (LOCATE(:keyword, p.name) > 0
               OR LOCATE(:keyword, p.artistName) > 0)
          AND (:category IS NULL OR p.category = :category)
          AND (:colorId IS NULL OR EXISTS (
              SELECT 1 FROM ProductColor pc
              WHERE pc.productId = p.id AND pc.colorId = :colorId))
          AND (:themeId IS NULL OR EXISTS (
              SELECT 1 FROM ProductTheme pt
              WHERE pt.productId = p.id AND pt.themeId = :themeId))
        """)
    Page<ProductResponseDto> searchProduct(@Param("userId") Integer userId,
                                           @Param("status") ProductStatus status,
                                           @Param("excludedSource") ProductSource excludedSource,
                                           @Param("available") boolean available,
                                           @Param("userProductStatus") UserProductStatus userProductStatus,
                                           @Param("keyword") String keyword,
                                           @Param("category") ProductCategory category,
                                           @Param("colorId") Integer colorId,
                                           @Param("themeId") Integer themeId,
                                           Pageable pageable);
}
