package com.moadakku.reco.dto;

// 대체 문구 추천 요청: 조합에서 바꾸고 싶은 문구(user_product.id)
public record RecoAlternativesRequestDto(Integer replaceItemId) {
}
