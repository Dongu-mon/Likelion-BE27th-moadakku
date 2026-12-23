package com.moadakku.notification.repository;

import com.moadakku.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    // 본인 알림만 읽음 처리할 수 있도록 수신자와 함 께 조회한다.
    Optional<Notification> findByIdAndReceiverId(Integer id, Integer receiverId);

    // 목록에서 유형 코드와 이동 정보를 함께 쓰므로 유형을 같이 가져온다.
    @EntityGraph(attributePaths = "notificationType")
    Page<Notification> findAllByReceiverId(Integer receiverId, Pageable pageable);

    @EntityGraph(attributePaths = "notificationType")
    Page<Notification> findAllByReceiverIdAndReadFalse(Integer receiverId, Pageable pageable);

    long countByReceiverIdAndReadFalse(Integer receiverId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notification n set n.read = true where n.receiver.id = :receiverId and n.read = false")
    int markAllAsReadByReceiverId(@Param("receiverId") Integer receiverId);
}
