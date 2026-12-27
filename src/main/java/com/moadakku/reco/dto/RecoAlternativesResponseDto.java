package com.moadakku.reco.dto;

import java.util.List;

// 대체 문구 추천 결과: 같은 종류의 보유 문구 최대 3개. 점수는 내보내지 않는다
public record RecoAlternativesResponseDto(List<RecoItemDto> alternatives, String reasonSummary) {
}
