package com.moadakku.product.repository;

import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.entity.UserProduct;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface UserProductRepository extends JpaRepository<UserProduct, Integer> {

    // 이 문구가 내 문구함에 있는지 확인
    Optional<UserProduct> findByUserIdAndProductId(Integer userId, Integer productId);

    // 상태를 바꿀 문구가 내 것인지 확인
    Optional<UserProduct> findByIdAndUserId(Integer id, Integer userId);

    // 내 문구함의 상태별 개수
    long countByUserIdAndStatus(Integer userId, UserProductStatus status);

    // 내 문구함 조회. 삭제한 문구는 나오지 않는다. status, category, colorId, themeId는 null이면 조건에서 빠진다
    @Query("""
        SELECT new com.moadakku.product.dto.UserProductItemResponseDto(
            up.id, p.id, p.name, p.artistName, p.category, p.imageUrl,
            up.status, up.usageCount, up.lastUsedDate, up.createdAt)
        FROM UserProduct up
        JOIN Product p ON p.id = up.productId
        WHERE up.userId = :userId
          AND up.status <> DELETED
          AND (:status IS NULL OR up.status = :status)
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
    Page<UserProductItemResponseDto> searchUserProduct(@Param("userId") Integer userId,
                                                       @Param("status") UserProductStatus status,
                                                       @Param("keyword") String keyword,
                                                       @Param("category") ProductCategory category,
                                                       @Param("colorId") Integer colorId,
                                                       @Param("themeId") Integer themeId,
                                                       Pageable pageable);

    // 사용 기록을 쓸 때 고를 문구 목록
    @Query("""
        SELECT new com.moadakku.product.dto.UserProductItemResponseDto(
            up.id, p.id, p.name, p.artistName, p.category, p.imageUrl,
            up.status, up.usageCount, up.lastUsedDate, up.createdAt)
        FROM UserProduct up
        JOIN Product p ON p.id = up.productId
        WHERE up.userId = :userId
          AND up.status = :status
        ORDER BY up.id DESC
        """)
    List<UserProductItemResponseDto> findItems(@Param("userId") Integer userId,
                                               @Param("status") UserProductStatus status);

    // 잠자는 문구 선별. 마지막 사용일이 없으면 문구함 등록일을 기준으로 본다
    @Query("""
        SELECT new com.moadakku.product.dto.UserProductItemResponseDto(
            up.id, p.id, p.name, p.artistName, p.category, p.imageUrl,
            up.status, up.usageCount, up.lastUsedDate, up.createdAt)
        FROM UserProduct up
        JOIN Product p ON p.id = up.productId
        WHERE up.userId = :userId
          AND up.status = :status
          AND COALESCE(up.lastUsedDate, CAST(up.createdAt AS LocalDate)) <= :baseDate
        ORDER BY COALESCE(up.lastUsedDate, CAST(up.createdAt AS LocalDate)), up.createdAt DESC, up.id DESC
        """)
    List<UserProductItemResponseDto> findSleepingItems(@Param("userId") Integer userId,
                                                       @Param("status") UserProductStatus status,
                                                       @Param("baseDate") LocalDate baseDate);

    // 사용 횟수를 1 늘리고, 더 최근에 썼을 때만 마지막 사용일을 바꾼다. 바뀐 문구 수를 돌려준다
    // DB에서 바로 더해서, 기록을 동시에 저장해도 횟수가 빠지지 않는다
    @Modifying
    @Query("""
        UPDATE UserProduct up
        SET up.usageCount = up.usageCount + 1,
            up.lastUsedDate = CASE WHEN up.lastUsedDate > :usedDate THEN up.lastUsedDate ELSE :usedDate END
        WHERE up.id IN :userProductIds
          AND up.userId = :userId
          AND up.status = :status
        """)
    int addUsage(@Param("userId") Integer userId,
                 @Param("status") UserProductStatus status,
                 @Param("userProductIds") List<Integer> userProductIds,
                 @Param("usedDate") LocalDate usedDate);
}
