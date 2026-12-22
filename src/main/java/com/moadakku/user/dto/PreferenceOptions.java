package com.moadakku.user.dto;

import com.moadakku.color.dto.ColorResponseDto;
import com.moadakku.color.entity.Color;
import com.moadakku.theme.dto.ThemeResponseDto;
import com.moadakku.theme.entity.Theme;

import java.util.List;

// 회원가입과 프로필 수정 화면에서 고를 수 있는 색상·테마 목록
public record PreferenceOptions(List<ColorResponseDto> colors, List<ThemeResponseDto> themes) {

    public static PreferenceOptions of(List<Color> colors, List<Theme> themes) {
        return new PreferenceOptions(
            colors.stream().map(ColorResponseDto::from).toList(),
            themes.stream().map(ThemeResponseDto::from).toList()
        );
    }

    // 목록이 아직 DB에 없으면 고를 수 없으므로 선택을 요구하지 않는다
    public boolean isReady() {
        return !colors.isEmpty() && !themes.isEmpty();
    }

    // 색상과 테마를 목록에서 하나씩 골랐는지 확인
    public boolean accepts(Integer colorId, Integer themeId) {
        return !isReady() || (hasColor(colorId) && hasTheme(themeId));
    }

    public boolean hasColor(Integer id) {
        return colors.stream().anyMatch(color -> color.id().equals(id));
    }

    public boolean hasTheme(Integer id) {
        return themes.stream().anyMatch(theme -> theme.id().equals(id));
    }
}
