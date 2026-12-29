package com.moadakku.product.repository;

import com.moadakku.product.dto.ProductResponseDto;
import com.moadakku.product.entity.Product;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.ProductSource;
import com.moadakku.product.enums.ProductStatus;
import com.moadakku.product.enums.UserProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Integer> {

    // 태그 검수 저장처럼 지우고 다시 넣는 작업을 한 줄로 세울 때 쓴다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    java.util.Optional<Product> findByIdForUpdate(@Param("id") Integer id);

    // 전체 문구 검색. userId는 내 문구함 상태를 함께 가져올 때 쓴다
    // userProductStatus, category, colorId, themeId는 null이면 조건에서 빠진다
    // available이 true면 등록 가능한 문구(내 문구함에 없거나 소진·삭제한 문구)만 찾는다
    @Query("""
        SELECT new com.moadakku.product.dto.ProductResponseDto(
            p.id, p.name, p.artistName, p.category, p.imageUrl, up.status)
        FROM Product p
        LEFT JOIN UserProduct up ON up.productId = p.id AND up.userId = :userId
        WHERE p.status = :status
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
                                           @Param("available") boolean available,
                                           @Param("userProductStatus") UserProductStatus userProductStatus,
                                           @Param("keyword") String keyword,
                                           @Param("category") ProductCategory category,
                                           @Param("colorId") Integer colorId,
                                           @Param("themeId") Integer themeId,
                                           Pageable pageable);


    // 관리자 상품 목록: 숨기지 않은 문구를 출처와 상관없이 조회한다
    // source, keyword, category가 null이면 조건에서 빠진다 (source=USER면 회원 등록 문구만)
    @Query("""
          SELECT p FROM Product p
          WHERE p.status = :status
            AND (:source IS NULL OR p.source = :source)
            AND (:keyword IS NULL
                 OR p.name LIKE CONCAT('%', :keyword, '%')
                 OR p.artistName LIKE CONCAT('%', :keyword, '%'))
            AND (:category IS NULL OR p.category = :category)
          """)
    Page<Product> searchAdminProducts(@Param("status") ProductStatus status,
                                      @Param("source") ProductSource source,
                                      @Param("keyword") String keyword,
                                      @Param("category") ProductCategory category,
                                      Pageable pageable);

    // ACTIVE 상태인 같은 상품명 + 작가명의 상품이 있는지 확인
    boolean existsByNameAndArtistNameAndSourceNotAndStatus(String name, String artistName,
                                                           ProductSource source, ProductStatus status);

    // 수정할 때 중복 확인: 자기 자신과 숨긴 상품은 제외
    boolean existsByNameAndArtistNameAndSourceNotAndIdNotAndStatus(String name, String artistName,
                                                                   ProductSource source, Integer id,
                                                                   ProductStatus status);
}
