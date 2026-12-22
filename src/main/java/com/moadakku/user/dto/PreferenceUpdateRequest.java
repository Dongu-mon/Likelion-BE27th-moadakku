package com.moadakku.user.dto;

// 선호 설정 입력값. 목록에 있는 값인지는 컨트롤러에서 확인한다
public record PreferenceUpdateRequest(Integer colorId, Integer themeId) {
}
