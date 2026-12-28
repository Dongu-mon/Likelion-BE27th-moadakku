package com.moadakku.product.dto;

import com.moadakku.product.enums.ProductColorType;

import java.math.BigDecimal;

public record ProductColorTagDto(Integer colorId, String name, ProductColorType colorType,
                                 BigDecimal colorRatio, boolean isAi) {
}
