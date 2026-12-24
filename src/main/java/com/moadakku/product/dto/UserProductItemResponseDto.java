package com.moadakku.product.dto;

import com.moadakku.product.enums.ProductCategory;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 내 문구함의 문구 하나. 사용 기록 작성과 잠자는 문구 선별에 쓴다
public record UserProductItemResponseDto(
    Integer userProductId,
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    LocalDate lastUsedDate,    // 아직 안 썼으면 null
    LocalDateTime registeredAt
) {
}
