package com.moadakku.notification.dto;

// 알림 한 건 읽음 처리 응답.
public record NotificationReadResponseDto(
    Integer notificationId,
    boolean isRead
) {
}
