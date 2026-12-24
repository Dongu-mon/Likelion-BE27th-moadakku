package com.moadakku.product.dto;

import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;

// 문구 카드 한 장에 보여줄 값
public record ProductResponseDto(
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    UserProductStatus userProductStatus // 내 문구함에 없으면 null
) {
}
