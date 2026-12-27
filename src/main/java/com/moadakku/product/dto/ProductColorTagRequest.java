package com.moadakku.product.dto;

import com.moadakku.product.enums.ProductColorType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ProductColorTagRequest(
    @NotNull(message = "색상을 선택해 주세요.") Integer colorId,
    @NotNull(message = "대표색·보조색을 선택해 주세요.") ProductColorType colorType,
    @NotNull(message = "비율을 입력해 주세요.")
    @DecimalMin(value = "0", message = "비율은 0~100% 사이로 입력해 주세요.")
    @DecimalMax(value = "1", message = "비율은 0~100% 사이로 입력해 주세요.")
    @Digits(integer = 1, fraction = 3, message = "비율은 소수 셋째 자리까지 입력할 수 있어요.")
    BigDecimal colorRatio
) {
}
