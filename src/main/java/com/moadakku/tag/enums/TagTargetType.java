package com.moadakku.tag.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 태그를 붙일 대상. 문구는 테마를 1개만 갖는다
@Getter
@RequiredArgsConstructor
public enum TagTargetType {
    POST(3, "여러 문구를 붙여 꾸민 다이어리 작품"),
    PRODUCT(1, "스티커·메모지 같은 문구 상품");

    private final int maxThemeCount;
    private final String description;
}
