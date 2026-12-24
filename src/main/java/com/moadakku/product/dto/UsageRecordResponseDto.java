package com.moadakku.product.dto;

import java.time.LocalDate;
import java.util.List;

// 저장한 사용 기록
public record UsageRecordResponseDto(
    Integer usageId,
    LocalDate usedDate,
    List<Item> items
) {
    public record Item(Integer userProductId) {
    }
}
