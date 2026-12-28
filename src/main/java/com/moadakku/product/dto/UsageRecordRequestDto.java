package com.moadakku.product.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;
import java.util.List;

// 사용 기록을 저장할 때 받는 값. itemIds는 내 문구함의 문구 ID(user_product.id)다
public record UsageRecordRequestDto(

    @NotNull(message = "사용일을 골라 주세요.")
    @PastOrPresent(message = "사용일은 오늘이나 이전 날짜만 고를 수 있어요.")
    LocalDate usedDate,

    @NotEmpty(message = "사용한 문구를 1개 이상 골라 주세요.")
    List<@NotNull Integer> itemIds,

    // 추천 조합을 불러와 만든 기록이면 조합 ID, 아니면 null
    Integer combinationId
) {
}
