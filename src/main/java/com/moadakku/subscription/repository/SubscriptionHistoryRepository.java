package com.moadakku.subscription.repository;

import com.moadakku.subscription.entity.SubscriptionHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubscriptionHistoryRepository extends JpaRepository<SubscriptionHistory, Integer> {

    // 관리자 구독 상세: 상태가 바뀐 이력을 일어난 순서대로
    List<SubscriptionHistory> findAllBySubscription_IdOrderByIdAsc(Integer subscriptionId);
}
