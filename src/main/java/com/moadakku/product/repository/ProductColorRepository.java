package com.moadakku.product.repository;

import com.moadakku.product.entity.ProductColor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductColorRepository extends JpaRepository<ProductColor, Integer> {

    // 문구 하나에 붙은 색상 조회
    List<ProductColor> findAllByProductId(Integer productId);
}
