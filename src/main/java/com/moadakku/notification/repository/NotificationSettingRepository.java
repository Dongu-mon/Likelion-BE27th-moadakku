package com.moadakku.notification.repository;

import com.moadakku.notification.entity.NotificationSetting;
import com.moadakku.notification.enums.NotificationTypeCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, Integer> {

    Optional<NotificationSetting> findByUserIdAndNotificationTypeCode(Integer userId, NotificationTypeCode code);
}
