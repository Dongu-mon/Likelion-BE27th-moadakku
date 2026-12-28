package com.moadakku.admin.dto;

import com.moadakku.report.entity.Report;
import com.moadakku.report.enums.ReportStatus;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public record AdminReportHandleResponse(Integer reportId, ReportStatus status, OffsetDateTime handledAt) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static AdminReportHandleResponse from(Report r) {
        return new AdminReportHandleResponse(r.getId(), r.getStatus(),
            r.getHandledAt().atZone(SEOUL).toOffsetDateTime());
    }
}
