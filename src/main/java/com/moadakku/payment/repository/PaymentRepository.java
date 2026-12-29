package com.moadakku.payment.repository;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Integer> {


    Optional<Payment> findBySubscription_IdAndBillingDate(Integer subscriptionId, LocalDate billingDate);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Integer id);

    // 결과가 정해지지 않은 결제가 남아 있는지 확인할 때 사용
    Optional<Payment> findFirstBySubscription_IdAndStatusOrderByIdDesc(Integer subscriptionId, PaymentStatus status);

    // 내 결제만 조회
    Optional<Payment> findByIdAndSubscription_User_Id(Integer id, Integer userId);

    // 내 결제 내역
    Page<Payment> findBySubscription_User_IdAndStatusIn(Integer userId, List<PaymentStatus> statuses, Pageable pageable);

    // 정기결제 대상: 결제일이 된 구독 중 회원. 서버가 꺼져 지난 결제일을 놓친 구독도 포함한다
    @Query("""
        select s.id from Subscription s
        where s.status = com.moadakku.subscription.enums.SubscriptionStatus.ACTIVE
          and s.nextPaymentDate <= :today
          and s.user.status <> com.moadakku.user.enums.UserStatus.WITHDRAWN
        order by s.id
        """)
    List<Integer> findDueSubscriptionIds(@Param("today") LocalDate today);

    // 재시도 대상: 유예 중인 구독과, 토스 응답을 못 받아 결과를 모르는 결제(READY)가 남은 구독
    // READY는 결제일과 상관없이 찾는다. 첫 결제(다음 결제일이 아직 없음)와 유예 마지막 날 결제도 다시 확인하기 위해서다
    @Query("""
        select s.id from Subscription s
        where (s.status = com.moadakku.subscription.enums.SubscriptionStatus.GRACE
               and s.graceEndAt > :now
               and s.user.status <> com.moadakku.user.enums.UserStatus.WITHDRAWN)
           or exists (select p.id from Payment p
                      where p.subscription = s
                        and p.status = com.moadakku.payment.enums.PaymentStatus.READY)
        order by s.id
        """)
    List<Integer> findRetrySubscriptionIds(@Param("now") LocalDateTime now);

    // 관리자 결제 내역: 조건 값이 null이면 그 조건은 쓰지 않는다. 기간은 결제일(billingDate) 기준
    @EntityGraph(attributePaths = {"subscription", "subscription.user"})
    @Query("""
        select p from Payment p
        where (:status is null or p.status = :status)
          and (:subscriptionId is null or p.subscription.id = :subscriptionId)
          and (:userId is null or p.subscription.user.id = :userId)
          and (:keyword is null
               or p.subscription.user.nickname like concat('%', :keyword, '%')
               or p.subscription.user.loginId like concat('%', :keyword, '%'))
          and (:from is null or p.billingDate >= :from)
          and (:to is null or p.billingDate <= :to)
        """)
    Page<Payment> searchForAdmin(@Param("status") PaymentStatus status,
                                 @Param("subscriptionId") Integer subscriptionId,
                                 @Param("userId") Integer userId,
                                 @Param("keyword") String keyword,
                                 @Param("from") LocalDate from,
                                 @Param("to") LocalDate to,
                                 Pageable pageable);
}
