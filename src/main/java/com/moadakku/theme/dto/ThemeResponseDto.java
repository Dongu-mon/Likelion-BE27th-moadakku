package com.moadakku.theme.dto;

import com.moadakku.theme.entity.Theme;

// 화면에 보여줄 테마
public record ThemeResponseDto(Integer id, String name) {

    public static ThemeResponseDto from(Theme theme) {
        return new ThemeResponseDto(theme.getId(), theme.getName());
    }
}
