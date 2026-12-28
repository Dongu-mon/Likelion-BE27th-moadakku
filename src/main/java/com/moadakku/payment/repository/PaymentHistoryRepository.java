package com.moadakku.payment.repository;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.entity.PaymentHistory;
import com.moadakku.payment.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentHistoryRepository extends JpaRepository<PaymentHistory, Integer> {


    boolean existsByPayment_Subscription_IdAndStatusAndCreatedAtGreaterThanEqual(
        Integer subscriptionId, PaymentStatus status, LocalDateTime from);

    // 환불 일시를 확인할 때 사용
    Optional<PaymentHistory> findFirstByPayment_IdAndStatusOrderByIdDesc(Integer paymentId, PaymentStatus status);

    List<PaymentHistory> findByPaymentInAndStatus(List<Payment> payments, PaymentStatus status);
}
