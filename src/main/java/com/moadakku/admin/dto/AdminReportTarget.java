package com.moadakku.admin.dto;

public record AdminReportTarget(boolean found, String authorNickname, String content,
                                String status, String viewUrl) {
    public static AdminReportTarget missing() {
        return new AdminReportTarget(false, null, null, null, null);
    }
}
