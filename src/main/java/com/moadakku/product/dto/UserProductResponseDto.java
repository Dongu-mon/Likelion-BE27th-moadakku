package com.moadakku.product.dto;

import com.moadakku.product.entity.UserProduct;
import com.moadakku.product.enums.UserProductStatus;

import java.time.LocalDateTime;

// 문구함에 담거나 상태를 바꾼 결과
public record UserProductResponseDto(
    Integer userProductId,
    UserProductStatus status,
    LocalDateTime registeredAt
) {
    public static UserProductResponseDto from(UserProduct userProduct) {
        return new UserProductResponseDto(
            userProduct.getId(), userProduct.getStatus(), userProduct.getCreatedAt());
    }
}
