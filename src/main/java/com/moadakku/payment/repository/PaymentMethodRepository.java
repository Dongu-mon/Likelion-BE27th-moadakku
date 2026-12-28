package com.moadakku.payment.repository;

import com.moadakku.payment.entity.PaymentMethod;
import com.moadakku.payment.enums.PaymentMethodStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Integer> {


    Optional<PaymentMethod> findByUser_IdAndStatus(Integer userId, PaymentMethodStatus status);
}
