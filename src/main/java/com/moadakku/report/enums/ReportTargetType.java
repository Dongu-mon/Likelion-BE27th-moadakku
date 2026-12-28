package com.moadakku.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportTargetType {
    POST("작품"),
    COMMENT("댓글"),
    CHAT_MSG("채팅");

    private final String label;
}
