package com.moadakku.product.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;

// 문구 카드 한 장에 보여줄 값. 문구 검색 API의 응답으로도 쓴다
public record ProductResponseDto(
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    @JsonIgnore UserProductStatus userProductStatus // 내 문구함에 없으면 null. API 응답에는 넣지 않는다
) {
    // API 응답의 보유 여부. 내 문구함에 보유 중으로 있을 때만 true다
    @JsonProperty("owned")
    public boolean owned() {
        return userProductStatus == UserProductStatus.ACTIVE;
    }
}
