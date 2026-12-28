package com.moadakku.admin.dto;

import com.moadakku.report.enums.ReportAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class AdminReportHandleRequest {
    @NotNull(message = "처리 방식을 선택해 주세요.")
    private ReportAction action;

    @Size(max = 500, message = "메모는 500자 이하로 입력해 주세요.")
    private String memo;
}
