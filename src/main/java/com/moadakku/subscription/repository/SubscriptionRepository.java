package com.moadakku.subscription.repository;

import com.moadakku.subscription.entity.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Integer> {

    // 회원의 구독 조회
    Optional<Subscription> findByUser_Id(Integer userId);
}
