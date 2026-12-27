package com.moadakku.reco.dto;

import java.util.List;

// 조합 추천 결과: 기준 문구 1개와 추천 문구 3개. 점수는 담지 않는다 (화면·응답에 내보내지 않음)
public record RecoResultDto(
    Integer sessionId,
    Integer combinationId,
    RecoItemDto base,
    List<RecoItemDto> picks,
    List<String> reasons
) {
}
