package com.moadakku.reco.dto;

// 조합 추천 가능 여부 (API 명세서: GET /api/me/recommendations/eligibility)
// remainingCount: 오늘 남은 무료 횟수. 플러스 회원이거나 제한이 없으면 null
// reason: 추천할 수 없는 이유. 가능하면 null
public record RecoEligibilityDto(
    boolean eligible,
    int ownedEligibleCount,
    Integer remainingCount,
    boolean isPlus,
    String reason
) {
}
