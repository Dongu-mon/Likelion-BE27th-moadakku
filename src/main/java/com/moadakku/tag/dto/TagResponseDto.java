package com.moadakku.tag.dto;

import com.moadakku.color.entity.Color;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.tag.enums.TagType;
import com.moadakku.theme.entity.Theme;

// 태그 하나. 색상·테마의 id는 DB 번호, 문구 종류의 id는 코드(STICKER 등)
public record TagResponseDto(Object id, String label, TagType type) {

    public static TagResponseDto from(ProductCategory category) {
        return new TagResponseDto(category.name(), category.getDisplayName(), TagType.CATEGORY);
    }

    public static TagResponseDto from(Color color) {
        return new TagResponseDto(color.getId(), color.getName(), TagType.COLOR);
    }

    public static TagResponseDto from(Theme theme) {
        return new TagResponseDto(theme.getId(), theme.getName(), TagType.THEME);
    }
}
