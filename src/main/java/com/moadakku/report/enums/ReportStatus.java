package com.moadakku.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportStatus {

    PENDING("대기"),
    HIDDEN("숨김"),
    DELETED("삭제"),
    REJECTED("반려");

    private final String label;
}
