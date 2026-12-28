package com.moadakku.report.dto;

import com.moadakku.report.entity.Report;
import com.moadakku.report.enums.ReportStatus;

public record ReportCreateResponseDto(Integer reportId, ReportStatus status) {

    public static ReportCreateResponseDto from(Report report) {
        return new ReportCreateResponseDto(report.getId(), report.getStatus());
    }
}
