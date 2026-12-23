package com.moadakku.notification.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.notification.enums.NotificationSourceType;
import com.moadakku.notification.enums.NotificationTypeCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 알림 유형. 초기 데이터(data.sql)로만 등록하고 화면에서 추가·수정하지 않는다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "notification_type")
public class NotificationType extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(name = "code", nullable = false, length = 30, unique = true)
    private NotificationTypeCode code;

    @Column(name = "display_name", nullable = false, length = 30)
    private String displayName;

    // 이동할 화면이 없는 시스템 알림은 NULL
    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", length = 20)
    private NotificationSourceType sourceType;
}
