package com.moadakku.tag.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.moadakku.color.entity.Color;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.ProductColorType;
import com.moadakku.tag.enums.TagType;
import com.moadakku.theme.entity.Theme;

import java.io.Serializable;
import java.math.BigDecimal;

// 태그 하나. 색상·테마의 id는 DB 번호, 문구 종류의 id는 코드(STICKER 등)
// colorType과 colorRatio는 사진을 분석한 색상 태그에만 있다
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TagResponseDto(Object id, String label, TagType type,
                             ProductColorType colorType, BigDecimal colorRatio) implements Serializable {

    public static TagResponseDto from(ProductCategory category) {
        return new TagResponseDto(category.name(), category.getDisplayName(), TagType.CATEGORY, null, null);
    }

    public static TagResponseDto from(Color color) {
        return new TagResponseDto(color.getId(), color.getName(), TagType.COLOR, null, null);
    }

    public static TagResponseDto from(Theme theme) {
        return new TagResponseDto(theme.getId(), theme.getName(), TagType.THEME, null, null);
    }

    public TagResponseDto withColor(ProductColorType colorType, BigDecimal colorRatio) {
        return new TagResponseDto(id, label, type, colorType, colorRatio);
    }
}
