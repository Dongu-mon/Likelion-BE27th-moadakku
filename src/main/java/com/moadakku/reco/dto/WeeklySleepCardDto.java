package com.moadakku.reco.dto;

import com.moadakku.product.dto.SleepWeeklyItemDto;

// 이번 주 잠자는 문구 하나와 그 문구로 만든 활용 조합. 조합을 못 만들었으면 sessionId는 null
public record WeeklySleepCardDto(SleepWeeklyItemDto item, Integer sessionId) {

    public boolean hasCombination() {
        return sessionId != null;
    }
}
