package com.moadakku.notification.event;

import com.moadakku.notification.entity.Notification;

/**
 * 알림이 저장됐다는 이벤트. 커밋된 뒤 접속 중인 회원에게 실시간으로 보낸다.
 */
public record NotificationSavedEvent(Notification notification) {
}
