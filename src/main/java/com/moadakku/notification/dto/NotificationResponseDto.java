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
    String senderProfileImageUrl,   // 시스템 알림이거나 사진이 없으면 null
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
            notification.getSender() == null ? null : notification.getSender().getProfileImageUrl(),
            notification.getCreatedAt().atZone(SEOUL).toOffsetDateTime(),
            notification.isRead()
        );
    }
}
