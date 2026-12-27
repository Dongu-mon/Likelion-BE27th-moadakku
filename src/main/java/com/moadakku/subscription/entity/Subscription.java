package com.moadakku.subscription.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 모꾸 플러스 구독 (회원당 1개)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "subscription")
public class Subscription extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status = SubscriptionStatus.PENDING;

    // 첫 결제 일시. 이 날짜의 '일'이 매달 결제일
    @Column(name = "start_at")
    private LocalDateTime startAt;

    @Column(name = "end_at")
    private LocalDateTime endAt;

    @Column(name = "is_auto_renew", nullable = false)
    private boolean autoRenew = true;

    @Column(name = "next_payment_date")
    private LocalDate nextPaymentDate;

    // 유료 기능을 처음 쓴 일시 (환불 판단용)
    @Column(name = "first_used_at")
    private LocalDateTime firstUsedAt;

    @Column(name = "grace_end_at")
    private LocalDateTime graceEndAt;

    public Subscription(User user) {
        this.user = user;
    }
}
