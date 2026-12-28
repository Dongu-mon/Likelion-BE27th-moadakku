package com.moadakku.report.dto;

import com.moadakku.report.enums.ReportTargetType;

public record ReportTarget(ReportTargetType type, Integer id, Integer ownerId,
                           String preview, String returnUrl) {
}
