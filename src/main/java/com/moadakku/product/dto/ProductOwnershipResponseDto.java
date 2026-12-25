package com.moadakku.product.dto;

import com.moadakku.product.enums.UserProductStatus;

// 문구 보유 여부. registered는 문구함에 있는지, owned는 보유 중인지를 뜻한다
public record ProductOwnershipResponseDto(
    boolean registered,
    boolean owned,
    UserProductStatus status, // 내 문구함에 없으면 null
    Integer userProductId     // 내 문구함에 없으면 null
) {
    public static ProductOwnershipResponseDto from(ProductDetailResponseDto product) {
        return new ProductOwnershipResponseDto(
            product.userProductId() != null, product.userProductStatus() == UserProductStatus.ACTIVE,
            product.userProductStatus(), product.userProductId());
    }
}
