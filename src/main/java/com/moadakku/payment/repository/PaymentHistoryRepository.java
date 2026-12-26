package com.moadakku.payment.repository;

import com.moadakku.payment.entity.PaymentHistory;
import com.moadakku.payment.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface PaymentHistoryRepository extends JpaRepository<PaymentHistory, Integer> {


    boolean existsByPayment_Subscription_IdAndStatusAndCreatedAtGreaterThanEqual(
        Integer subscriptionId, PaymentStatus status, LocalDateTime from);
}
