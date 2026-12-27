package com.moadakku.reco.dto;

import com.moadakku.product.dto.UserProductItemResponseDto;

// 조합 추천 화면의 문구 하나
public record RecoItemDto(
    Integer userProductId,
    Integer productId,
    String name,
    String artistName,
    String categoryName,
    String imageUrl
) {
    public static RecoItemDto from(UserProductItemResponseDto item) {
        return new RecoItemDto(
            item.userProductId(), item.productId(), item.name(), item.artistName(),
            item.category() == null ? "" : item.category().getDisplayName(),
            item.imageUrl());
    }
}
