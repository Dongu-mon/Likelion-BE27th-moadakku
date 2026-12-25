package com.moadakku.product.repository;

import com.moadakku.product.dto.UsageHistoryResponseDto;
import com.moadakku.product.entity.UsageRecordProduct;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UsageRecordProductRepository extends JpaRepository<UsageRecordProduct, Integer> {

    // 문구 하나의 사용 이력을 최근 순으로 조회. 함께 쓴 문구 수도 센다
    @Query("""
        SELECT new com.moadakku.product.dto.UsageHistoryResponseDto(
            ur.usedDate, ur.recoCombinationId,
            (SELECT COUNT(other) FROM UsageRecordProduct other WHERE other.usageRecordId = ur.id))
        FROM UsageRecordProduct urp
        JOIN UsageRecord ur ON ur.id = urp.usageRecordId
        WHERE urp.userProductId = :userProductId
        ORDER BY ur.usedDate DESC, ur.id DESC
        """)
    List<UsageHistoryResponseDto> findHistory(@Param("userProductId") Integer userProductId, Limit limit);
}
