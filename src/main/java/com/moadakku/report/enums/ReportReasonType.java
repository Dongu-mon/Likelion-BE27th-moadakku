package com.moadakku.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportReasonType {
    SPAM("광고 또는 스팸"),
    ABUSE("욕설 또는 비방"),
    OBSCENE("음란·부적절한 콘텐츠"),
    COPYRIGHT("저작권 침해"),
    PRIVACY("개인정보 노출"),
    ETC("기타");

    private final String label;
}
