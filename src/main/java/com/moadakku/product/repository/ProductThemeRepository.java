package com.moadakku.product.repository;

import com.moadakku.product.entity.ProductTheme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductThemeRepository extends JpaRepository<ProductTheme, Integer> {

    // 문구 하나에 붙은 테마 조회
    List<ProductTheme> findAllByProductId(Integer productId);
}
