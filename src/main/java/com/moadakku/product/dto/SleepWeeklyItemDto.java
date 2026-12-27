package com.moadakku.product.dto;

import com.moadakku.product.enums.ProductCategory;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 이번 주 잠자는 문구 한 개. 문구함 항목에 "며칠째 안 썼는지"를 더한 화면용 값이다
public record SleepWeeklyItemDto(
    Integer userProductId,
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    LocalDate lastUsedDate,   // 아직 안 썼으면 null
    long inactiveDays         // 기준일(마지막 사용일, 없으면 등록일)부터 오늘까지 지난 일수
) {
    public static SleepWeeklyItemDto of(UserProductItemResponseDto item, LocalDate today) {
        // 선별 쿼리와 같은 기준일: 마지막 사용일이 없으면 문구함 등록일
        LocalDate baseDate = item.lastUsedDate() != null
            ? item.lastUsedDate()
            : item.registeredAt().toLocalDate();
        return new SleepWeeklyItemDto(
            item.userProductId(), item.productId(), item.name(), item.artistName(),
            item.category(), item.imageUrl(), item.lastUsedDate(),
            ChronoUnit.DAYS.between(baseDate, today));
    }

    public boolean neverUsed() {
        return lastUsedDate == null;
    }

    public String categoryName() {
        return category == null ? "" : category.getDisplayName();
    }
}
