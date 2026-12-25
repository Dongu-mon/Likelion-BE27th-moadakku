package com.moadakku.product.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum UserProductStatus {
    ACTIVE("보유 중"),
    WISH("갖고 싶음"),
    EXHAUSTED("소진"),
    DELETED("삭제");

    private final String displayName;
}
