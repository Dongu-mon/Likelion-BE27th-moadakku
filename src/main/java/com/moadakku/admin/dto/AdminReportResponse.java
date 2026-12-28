package com.moadakku.admin.dto;

import com.moadakku.report.entity.Report;
import com.moadakku.report.enums.ReportReasonType;
import com.moadakku.report.enums.ReportStatus;
import com.moadakku.report.enums.ReportTargetType;

import java.time.LocalDateTime;

public record AdminReportResponse(Integer reportId, ReportTargetType targetType, Integer targetId,
                                  ReportReasonType reasonType, ReportStatus status, Integer reporterId,
                                  LocalDateTime createdAt) {
    public static AdminReportResponse from(Report r) {
        return new AdminReportResponse(r.getId(), r.getTargetType(), r.getTargetId(), r.getReasonType(),
            r.getStatus(), r.getReporter().getId(), r.getCreatedAt());
    }
}
