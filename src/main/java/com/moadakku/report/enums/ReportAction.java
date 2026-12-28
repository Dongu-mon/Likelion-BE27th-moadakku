package com.moadakku.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportAction {
    HIDE(ReportStatus.HIDDEN),
    DELETE(ReportStatus.DELETED),
    REJECT(ReportStatus.REJECTED);

    private final ReportStatus result;
}
