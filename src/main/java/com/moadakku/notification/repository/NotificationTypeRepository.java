package com.moadakku.notification.repository;

import com.moadakku.notification.entity.NotificationType;
import com.moadakku.notification.enums.NotificationTypeCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationTypeRepository extends JpaRepository<NotificationType, Integer> {

    Optional<NotificationType> findByCode(NotificationTypeCode code);
}
