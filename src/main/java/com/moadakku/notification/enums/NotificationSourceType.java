package com.moadakku.notification.enums;

/**
 * 알림을 눌렀을 때 이동할 발생지 종류. notification_type.source_type의 CHECK 제약과 같다.
 */
public enum NotificationSourceType {
    POST,
    COMMENT,
    CHAT_ROOM,
    USER,
    PAYMENT,
    RECO_SESSION
}
