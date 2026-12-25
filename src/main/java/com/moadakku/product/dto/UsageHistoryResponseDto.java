package com.moadakku.product.dto;

import java.time.LocalDate;

// 문구 상세의 사용 이력 한 줄
public record UsageHistoryResponseDto(
    LocalDate usedDate,
    Integer recoCombinationId, // 직접 고른 기록이면 null
    long productCount          // 그날 함께 쓴 문구 수
) {
}
