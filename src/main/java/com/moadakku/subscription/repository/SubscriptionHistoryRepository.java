package com.moadakku.subscription.repository;

import com.moadakku.subscription.entity.SubscriptionHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionHistoryRepository extends JpaRepository<SubscriptionHistory, Integer> {
}
