package com.moadakku.subscription.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.subscription.enums.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 구독 상태 변경 이력
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "subscription_history")
public class SubscriptionHistory extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_status", nullable = false, length = 20)
    private SubscriptionStatus subscriptionStatus;

    // 구독의 현재 상태를 그대로 남긴다
    public SubscriptionHistory(Subscription subscription) {
        this.subscription = subscription;
        this.subscriptionStatus = subscription.getStatus();
    }
}
