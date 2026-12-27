package com.moadakku.reco.dto;

import java.util.List;

// 사용 기록 화면으로 불러올 추천 조합: 조합 ID와 문구함 문구 ID들(기준 1개 + 추천 3개)
public record RecoLoadDto(Integer combinationId, List<Integer> itemIds) {
}
