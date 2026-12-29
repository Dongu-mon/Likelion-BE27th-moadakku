package com.moadakku.subscription.repository;

import com.moadakku.subscription.entity.Subscription;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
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
    // 유예 마지막 결제의 결과를 아직 모르면 만료하지 않는다. 결제 재시도가 결과를 확인한 뒤 다음 만료 때 처리된다
    @Query("""
        select s.id from Subscription s
        where (s.status = com.moadakku.subscription.enums.SubscriptionStatus.CANCEL_SCHEDULED
               and s.endAt <= :now)
           or (s.status = com.moadakku.subscription.enums.SubscriptionStatus.GRACE
               and s.graceEndAt <= :now
               and not exists (select p.id from com.moadakku.payment.entity.Payment p
                               where p.subscription = s
                                 and p.status = com.moadakku.payment.enums.PaymentStatus.READY))
        """)
    List<Integer> findOverdueIds(@Param("now") LocalDateTime now);
    long countByStatusIn(Collection<SubscriptionStatus> statuses);

    // 관리자 구독 내역: 조건 값이 null이면 그 조건은 쓰지 않는다. 검색어는 회원 아이디·닉네임
    @EntityGraph(attributePaths = "user")
    @Query("""
        select s from Subscription s
        where (:status is null or s.status = :status)
          and (:userId is null or s.user.id = :userId)
          and (:keyword is null
               or s.user.nickname like concat('%', :keyword, '%')
               or s.user.loginId like concat('%', :keyword, '%'))
        """)
    Page<Subscription> searchForAdmin(@Param("status") SubscriptionStatus status,
                                      @Param("userId") Integer userId,
                                      @Param("keyword") String keyword,
                                      Pageable pageable);
}
