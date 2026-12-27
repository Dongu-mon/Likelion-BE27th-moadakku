package com.moadakku.admin.dto;

import com.moadakku.product.enums.ProductCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.CodePointLength;
import org.springframework.web.multipart.MultipartFile;

public record AdminProductUpdateRequest(
    @NotBlank(message = "상품명을 입력해 주세요.")
    @CodePointLength(max = 100, message = "상품명은 100자까지 입력할 수 있어요.")
    String name,

    @NotBlank(message = "작가명을 입력해 주세요.")
    @CodePointLength(max = 30, message = "작가명은 30자까지 입력할 수 있어요.")
    String artistName,

    @NotNull(message = "종류를 선택해 주세요.")
    ProductCategory category,

    MultipartFile image
) {
}
