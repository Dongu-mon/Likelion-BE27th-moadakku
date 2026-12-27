package com.moadakku.admin.dto;

import com.moadakku.product.dto.ProductColorTagRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AutoTagUpdateRequest(
    @NotNull(message = "색상 목록이 필요해요.") List<@Valid ProductColorTagRequest> colors,
    @NotNull(message = "테마 목록이 필요해요.") List<@NotNull(message = "테마를 선택해 주세요.") Integer> themeIds
) {
}
