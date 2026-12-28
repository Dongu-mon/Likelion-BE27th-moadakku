package com.moadakku.admin.dto;

import java.time.LocalDateTime;

public record AdminReportDetailResponse(AdminReportResponse report, String content, String memo,
                                        LocalDateTime handledAt, AdminReportTarget target,
                                        long pendingCountOfTarget) {
}
