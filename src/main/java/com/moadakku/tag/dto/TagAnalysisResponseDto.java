package com.moadakku.tag.dto;

import java.util.List;

// 사진 분석 결과. 실패하면 tags가 비어 있고 message에 안내 문구가 들어간다
public record TagAnalysisResponseDto(String analysisId, List<TagResponseDto> tags,
                                     int attemptCount, boolean retryAllowed, String message) {
}
