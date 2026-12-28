package com.moadakku.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportTargetType {
    POST("작품"),
    COMMENT("댓글"),
    CHAT_MSG("채팅"),
    PRODUCT("문구");   // 회원이 등록해 모두에게 공개된 문구

    private final String label;
}
