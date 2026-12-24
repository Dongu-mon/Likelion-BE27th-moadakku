package com.moadakku.product.dto;

import com.moadakku.product.enums.UserProductStatus;
import jakarta.validation.constraints.NotNull;

// 내 문구함에 있는 문구의 상태를 바꿀 때 받는 값
public record UserProductStatusRequestDto(

    @NotNull(message = "문구 상태를 골라 주세요.")
    UserProductStatus status
) {
}
