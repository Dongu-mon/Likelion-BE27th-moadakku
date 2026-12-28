package com.moadakku.report.dto;

import com.moadakku.report.enums.ReportReasonType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class ReportCreateRequestDto {

    @NotNull(message = "신고 사유를 선택해 주세요.")
    private ReportReasonType reason;

    @Size(max = 500, message = "상세 내용은 500자 이하로 입력해 주세요.")
    private String content;

}
