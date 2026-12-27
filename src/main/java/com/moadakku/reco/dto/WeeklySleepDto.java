package com.moadakku.reco.dto;

import com.moadakku.product.dto.SleepSettingDto;

import java.util.List;

// 이번 주 잠자는 문구 추천 화면
public record WeeklySleepDto(
    SleepSettingDto setting,
    List<WeeklySleepCardDto> cards,
    int moreCount     // 이번 주 추천(3개) 밖의 잠자는 문구 수
) {
}
