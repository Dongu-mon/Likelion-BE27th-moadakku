package com.moadakku.subscription.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.YearMonth;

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
    // 플러스 기능을 쓸 수 있는 상태인지 (해지 예약과 유예도 기간 안에는 이용 가능)
    public boolean canUsePlus() {
        return status == SubscriptionStatus.ACTIVE
            || status == SubscriptionStatus.CANCEL_SCHEDULED
            || status == SubscriptionStatus.GRACE;
    }

    // 첫 결제나 재구독 결제 성공: 결제일을 기준으로 한 달을 시작한다
    public void activate(LocalDateTime approvedAt) {
        this.status = SubscriptionStatus.ACTIVE;
        this.startAt = approvedAt;
        this.endAt = approvedAt.plusMonths(1);
        this.nextPaymentDate = this.endAt.toLocalDate();
        this.autoRenew = true;
        this.firstUsedAt = null;   // 새 결제라 유료 기능 사용 기록을 비운다
        this.graceEndAt = null;
    }
    // 정기결제나 유예 중 결제 성공: 원래 결제일을 기준으로 한 달 늘린다
    public void renew() {
        YearMonth nextMonth = YearMonth.from(nextPaymentDate).plusMonths(1);
        int day = Math.min(startAt.getDayOfMonth(), nextMonth.lengthOfMonth());   // 없는 날짜면 말일

        this.nextPaymentDate = nextMonth.atDay(day);
        this.endAt = nextPaymentDate.atTime(startAt.toLocalTime());
        this.firstUsedAt = null;   // 새 결제라 유료 기능 사용 기록을 비운다
        this.graceEndAt = null;
        if (status == SubscriptionStatus.GRACE) {
            this.status = SubscriptionStatus.ACTIVE;
        }
    }

    // 정기결제 첫 실패: 결제일을 포함해 3일 동안 유예하고 4일째 0시에 끝난다
    public void startGracePeriod() {
        this.status = SubscriptionStatus.GRACE;
        this.graceEndAt = nextPaymentDate.plusDays(3).atStartOfDay();
    }

    // 만료: 환불, 해지 기간 종료, 유예 기간 종료
    public void expire() {
        this.status = SubscriptionStatus.EXPIRED;
        this.autoRenew = false;
        this.nextPaymentDate = null;
    }

    // 해지 예약: 다음 결제만 멈추고 종료일까지 이용한다   ← 여기부터 추가
    public void cancel() {
        this.status = SubscriptionStatus.CANCEL_SCHEDULED;
        this.autoRenew = false;
    }
    // 이용 기간이나 유예 기간이 끝났는지
    public boolean isOverdue(LocalDateTime now) {
        return switch (status) {
            case CANCEL_SCHEDULED -> !endAt.isAfter(now);
            case GRACE -> !graceEndAt.isAfter(now);
            default -> false;
        };
    }
    // 결제 후 유료 기능을 처음 쓴 시각만 남긴다 (환불 판단용)
    public void recordPlusUse(LocalDateTime usedAt) {
        if (canUsePlus() && firstUsedAt == null) {
            this.firstUsedAt = usedAt;
        }
    }
}





