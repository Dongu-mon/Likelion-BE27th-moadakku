package com.moadakku.color.dto;

import com.moadakku.color.entity.Color;

// 화면에 보여줄 색상
public record ColorResponseDto(Integer id, String name) {

    public static ColorResponseDto from(Color color) {
        return new ColorResponseDto(color.getId(), color.getName());
    }
}
