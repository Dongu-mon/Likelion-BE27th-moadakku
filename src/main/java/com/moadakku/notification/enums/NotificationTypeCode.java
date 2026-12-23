package com.moadakku.notification.enums;

/**
 * 알림 유형 코드. notification_type.code 값과 같아야 한다(ERD 알림 유형 메모, data.sql 참고).
 */
public enum NotificationTypeCode {
    LIKE,
    COMMENT,
    REPLY,
    FOLLOW,
    CHAT,
    SUBSCRIBE,
    SUBSCRIPTION_EXPIRE,
    PAYMENT_FAIL,
    REFUND,
    WEEKLY_SLEEP_RECO
}
