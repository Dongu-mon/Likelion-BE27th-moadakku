package com.moadakku.reco.dto;

import java.util.List;

// 대체 문구 추천 요청
// replaceItemId: 저장된 조합에서 바꾸려는 자리의 처음 추천 문구(user_product.id). 문구를 바꿔도 이 값은 그대로다
// currentItemIds: 지금 화면에 보이는 문구 4개(기준, 추천 1~3 순서). 이미 들어간 문구를 후보에서 빼고, 점수도 지금 조합 기준으로 계산한다. 없으면 저장된 조합을 쓴다
public record RecoAlternativesRequestDto(Integer replaceItemId, List<Integer> currentItemIds) {
}
