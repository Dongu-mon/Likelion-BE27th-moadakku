package com.moadakku.notification.enums;

import java.util.List;

import static com.moadakku.notification.enums.NotificationTypeCode.*;

// 알림함 탭. "전체" 탭은 분류 없이 조회한다
public enum NotificationCategory {
    ACTIVITY(List.of(LIKE, COMMENT, REPLY, FOLLOW, CHAT)),
    SUBSCRIPTION(List.of(SUBSCRIBE, SUBSCRIPTION_EXPIRE, PAYMENT_FAIL, REFUND)),
    WEEKLY(List.of(WEEKLY_SLEEP_RECO));

    private final List<NotificationTypeCode> codes;

    NotificationCategory(List<NotificationTypeCode> codes) {
        this.codes = codes;
    }

    public List<NotificationTypeCode> getCodes() {
        return codes;
    }
}
