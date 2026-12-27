package com.moadakku.reco.repository;

import com.moadakku.product.entity.ProductTheme;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;

// 조합 추천에서 여러 문구의 테마를 한 번에 가져온다
public interface RecoProductThemeRepository extends Repository<ProductTheme, Integer> {

    List<ProductTheme> findAllByProductIdIn(Collection<Integer> productIds);
}
