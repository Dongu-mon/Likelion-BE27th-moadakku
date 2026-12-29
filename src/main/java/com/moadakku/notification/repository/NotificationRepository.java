package com.moadakku.notification.repository;

import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.enums.NotificationTypeCode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    // 본인 알림만 읽음 처리할 수 있도록 수신자와 함 께 조회한다.
    Optional<Notification> findByIdAndReceiverId(Integer id, Integer receiverId);

    // 목록에서 유형 코드, 이동 정보, 보낸 회원의 프로필 사진을 함께 쓰므로 유형과 보낸 회원을 같이 가져온다.
    @EntityGraph(attributePaths = {"notificationType", "sender"})
    Page<Notification> findAllByReceiverId(Integer receiverId, Pageable pageable);

    @EntityGraph(attributePaths = {"notificationType", "sender"})
    Page<Notification> findAllByReceiverIdAndReadFalse(Integer receiverId, Pageable pageable);

    // 알림함 탭별 목록. 탭에 속한 유형만 조회한다
    @EntityGraph(attributePaths = {"notificationType", "sender"})
    @Query("select n from Notification n where n.receiver.id = :receiverId "
        + "and n.notificationType.code in :codes and (:unreadOnly = false or n.read = false)")
    Page<Notification> findAllByTypeCodes(@Param("receiverId") Integer receiverId,
                                          @Param("codes") List<NotificationTypeCode> codes,
                                          @Param("unreadOnly") boolean unreadOnly,
                                          Pageable pageable);

    long countByReceiverIdAndReadFalse(Integer receiverId);

    boolean existsByReceiverIdAndNotificationTypeCodeAndSourceIdAndReadFalse(
        Integer receiverId, NotificationTypeCode code, Integer sourceId);

    @Modifying
    @Query("""
        update Notification n set n.read = true
        where n.receiver.id = :receiverId
          and n.sourceId = :sourceId
          and n.read = false
          and n.notificationType.id in (select t.id from NotificationType t where t.code = :code)
        """)
    int markAsReadBySource(@Param("receiverId") Integer receiverId,
                           @Param("code") NotificationTypeCode code,
                           @Param("sourceId") Integer sourceId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notification n set n.read = true where n.receiver.id = :receiverId and n.read = false")
    int markAllAsReadByReceiverId(@Param("receiverId") Integer receiverId);
}
