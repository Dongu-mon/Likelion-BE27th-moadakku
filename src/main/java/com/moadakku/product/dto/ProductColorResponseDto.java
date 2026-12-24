package com.moadakku.product.dto;

import java.math.BigDecimal;

// 문구 상세에 보여줄 색상 하나
public record ProductColorResponseDto(
    String name,
    BigDecimal colorRatio
) {
}
