package com.moadakku.reco.dto;

import com.moadakku.product.dto.SleepWeeklyItemDto;

import java.util.List;

// GET /api/me/recommendations/idle-product 응답. week는 "2026-W51" 형식
public record IdleProductResponseDto(
    String week,
    List<SleepWeeklyItemDto> items,
    List<IdleCombinationDto> combinations
) {
}
