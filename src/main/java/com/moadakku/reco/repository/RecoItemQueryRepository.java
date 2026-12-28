package com.moadakku.reco.repository;

import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.entity.UserProduct;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

// 저장된 추천 결과를 다시 보여 줄 때 문구 정보를 한 번에 가져온다. 상태가 바뀐 문구도 포함한다
public interface RecoItemQueryRepository extends Repository<UserProduct, Integer> {

    @Query("""
        SELECT new com.moadakku.product.dto.UserProductItemResponseDto(
            up.id, p.id, p.name, p.artistName, p.category, p.imageUrl,
            up.status, up.usageCount, up.lastUsedDate, up.createdAt)
        FROM UserProduct up
        JOIN Product p ON p.id = up.productId
        WHERE up.userId = :userId
          AND up.id IN :ids
        """)
    List<UserProductItemResponseDto> findByUserIdAndIds(@Param("userId") Integer userId,
                                                        @Param("ids") Collection<Integer> ids);
}
