package com.moadakku.admin.dto;

import com.moadakku.admin.enums.AutoTagTargetType;
import com.moadakku.product.dto.ProductColorTagDto;
import com.moadakku.product.dto.ProductThemeTagDto;

import java.util.List;

public record AutoTagResponse(
    AutoTagTargetType targetType,
    Integer targetId,
    List<ProductColorTagDto> colors,
    List<ProductThemeTagDto> themes
) {
}
