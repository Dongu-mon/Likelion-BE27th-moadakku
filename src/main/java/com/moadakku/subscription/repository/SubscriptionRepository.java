package com.moadakku.subscription.repository;

import com.moadakku.subscription.entity.Subscription;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.moadakku.subscription.enums.SubscriptionStatus;
import java.util.Collection;
import java.time.LocalDateTime;
import java.util.List;

import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Integer> {

    // 회원의 구독 조회
    Optional<Subscription> findByUser_Id(Integer userId);

    // 상태를 바꿀 때 다른 요청이 끼어들지 못하게 잠그고 조회
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscription s where s.id = :id")
    Optional<Subscription> findByIdForUpdate(@Param("id") Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscription s where s.user.id = :userId")
    Optional<Subscription> findByUserIdForUpdate(@Param("userId") Integer userId);

    // 이용 기간이 끝난 해지 예약과 유예 기간이 끝난 구독
    @Query("""
        select s.id from Subscription s
        where (s.status = com.moadakku.subscription.enums.SubscriptionStatus.CANCEL_SCHEDULED
               and s.endAt <= :now)
           or (s.status = com.moadakku.subscription.enums.SubscriptionStatus.GRACE
               and s.graceEndAt <= :now)
        """)
    List<Integer> findOverdueIds(@Param("now") LocalDateTime now);
    long countByStatusIn(Collection<SubscriptionStatus> statuses);
}
