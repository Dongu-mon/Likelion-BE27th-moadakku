package com.moadakku.product.dto;

import com.moadakku.product.entity.SleepSetting;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;

// 잠자는 문구 추천 설정. 조회 결과와 저장 요청의 모양이 같아서 함께 쓴다
public record SleepSettingDto(

    @NotNull(message = "미사용 기간을 입력해 주세요.")
    @Min(value = 7, message = "미사용 기간은 7일 이상이어야 해요.")
    @Max(value = 180, message = "미사용 기간은 180일 이하여야 해요.")
    Integer inactiveDays,

    @NotNull(message = "추천 요일을 골라 주세요.")
    DayOfWeek weekday
) {
    public static SleepSettingDto from(SleepSetting sleepSetting) {
        return new SleepSettingDto(sleepSetting.getInactiveDays(), sleepSetting.getRecoWeekday());
    }
}
