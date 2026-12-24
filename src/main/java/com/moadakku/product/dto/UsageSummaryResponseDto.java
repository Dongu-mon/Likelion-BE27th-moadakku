package com.moadakku.product.dto;

import java.time.LocalDate;

// 문구 하나의 누적 사용 횟수와 마지막 사용일
public record UsageSummaryResponseDto(
    int usageCount,
    LocalDate lastUsedDate // 아직 안 썼으면 null
) {
}
