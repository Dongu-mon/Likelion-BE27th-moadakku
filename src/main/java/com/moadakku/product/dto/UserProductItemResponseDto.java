package com.moadakku.product.dto;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 내 문구함의 문구 하나. 내 문구함 목록 API, 사용 기록 작성, 잠자는 문구 선별에 함께 쓴다
// API 응답에는 명세서에 있는 값만 넣는다
@JsonIncludeProperties({"userProductId", "productId", "name", "status", "usageCount", "lastUsedDate"})
public record UserProductItemResponseDto(
    Integer userProductId,
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    UserProductStatus status,
    Integer usageCount,
    LocalDate lastUsedDate,    // 아직 안 썼으면 null
    LocalDateTime registeredAt
) {
}
