package com.moadakku.reco.dto;

import java.util.List;

// POST /api/me/recommendations/combinations 응답. 점수는 담지 않는다
public record RecoCombinationResponseDto(
    Integer sessionId,
    Integer combinationId,
    RecoItemDto baseItem,
    List<RecoItemDto> recommendedItems,
    String reasonSummary,
    Integer remainingCount     // 오늘 남은 무료 횟수. 무제한이면 null
) {
    public static RecoCombinationResponseDto of(RecoResultDto result, Integer remainingCount) {
        return new RecoCombinationResponseDto(
            result.sessionId(), result.combinationId(), result.base(), result.picks(),
            String.join(" ", result.reasons()), remainingCount);
    }
}
