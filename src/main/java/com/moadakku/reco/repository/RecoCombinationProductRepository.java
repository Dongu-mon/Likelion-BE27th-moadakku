package com.moadakku.reco.repository;

import com.moadakku.reco.entity.RecoCombinationProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface RecoCombinationProductRepository extends JpaRepository<RecoCombinationProduct, Integer> {

    List<RecoCombinationProduct> findAllByRecoCombinationIdOrderByIdAsc(Integer recoCombinationId);

    // 최근 추천 결과에 들어갔던 내 문구 (user_product.id). 최근 추천 감점에 쓴다
    @Query("""
        SELECT DISTINCT cp.userProductId
        FROM RecoCombinationProduct cp
        JOIN RecoCombination c ON c.id = cp.recoCombinationId
        JOIN RecoSession s ON s.id = c.recoSessionId
        WHERE s.userId = :userId
          AND s.createdAt >= :since
        """)
    List<Integer> findRecentUserProductIds(@Param("userId") Integer userId, @Param("since") LocalDateTime since);
}
