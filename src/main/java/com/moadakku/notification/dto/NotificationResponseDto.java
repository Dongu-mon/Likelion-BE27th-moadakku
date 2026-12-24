package com.moadakku.notification.dto;

import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.enums.NotificationSourceType;
import com.moadakku.notification.enums.NotificationTypeCode;

import java.time.OffsetDateTime;
import java.time.ZoneId;

// 알림 한 건 응답
public record NotificationResponseDto(
    Integer notificationId,
    NotificationTypeCode type,
    NotificationSourceType sourceType,
    Integer sourceId,
    String content,
    OffsetDateTime createdAt,
    boolean isRead
) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");


    public static NotificationResponseDto from(Notification notification) {
        return new NotificationResponseDto(
            notification.getId(),
            notification.getNotificationType().getCode(),
            notification.getNotificationType().getSourceType(),
            notification.getSourceId(),
            notification.getContent(),
            notification.getCreatedAt().atZone(SEOUL).toOffsetDateTime(),
            notification.isRead()
        );
    }
}
