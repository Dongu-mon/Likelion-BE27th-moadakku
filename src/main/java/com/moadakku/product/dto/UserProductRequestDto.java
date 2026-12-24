package com.moadakku.product.dto;

import com.moadakku.product.enums.UserProductStatus;
import jakarta.validation.constraints.NotNull;

// 검색한 문구를 내 문구함에 담을 때 받는 값. status를 보내지 않으면 보유 중으로 담는다
public record UserProductRequestDto(

    @NotNull(message = "문구를 골라 주세요.")
    Integer productId,

    UserProductStatus status
) {
    public UserProductRequestDto {
        status = status == null ? UserProductStatus.ACTIVE : status;
    }
}
