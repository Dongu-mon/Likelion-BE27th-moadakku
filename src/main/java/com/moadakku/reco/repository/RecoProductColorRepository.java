package com.moadakku.reco.repository;

import com.moadakku.product.entity.ProductColor;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;

// 조합 추천에서 여러 문구의 색상을 한 번에 가져온다 (문구마다 조회하면 쿼리가 많아진다)
public interface RecoProductColorRepository extends Repository<ProductColor, Integer> {

    List<ProductColor> findAllByProductIdIn(Collection<Integer> productIds);
}
