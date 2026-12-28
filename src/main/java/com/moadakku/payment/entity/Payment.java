package com.moadakku.payment.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.subscription.entity.Subscription;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;


@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "payment")
public class Payment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_method_id", nullable = false)
    private PaymentMethod paymentMethod;

    @Column(name = "order_id", nullable = false, length = 64, unique = true)
    private String orderId;

    // 토스가 승인하면서 주는 값. (환불할 때 필요)
    @Column(name = "payment_key", length = 200)
    private String paymentKey;

    @Column(nullable = false)
    private Integer amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.READY;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "billing_date", nullable = false)
    private LocalDate billingDate;

    public Payment(Subscription subscription, PaymentMethod paymentMethod,
                   String orderId, Integer amount, LocalDate billingDate) {
        this.subscription = subscription;
        this.paymentMethod = paymentMethod;
        this.orderId = orderId;
        this.amount = amount;
        this.billingDate = billingDate;
    }

    // 결제 성공
    public void approve(String paymentKey, LocalDateTime approvedAt) {
        checkStatus(PaymentStatus.READY);
        this.status = PaymentStatus.PAID;
        this.paymentKey = paymentKey;
        this.approvedAt = approvedAt;
    }

    // 결제 실패
    public void fail() {
        checkStatus(PaymentStatus.READY);
        this.status = PaymentStatus.FAILED;
    }

    // 실패시 결제 다시 시도
    public void retry(PaymentMethod paymentMethod, String orderId) {
        checkStatus(PaymentStatus.FAILED);
        this.status = PaymentStatus.READY;
        this.paymentMethod = paymentMethod;
        this.orderId = orderId;
    }

    // 환불 성공
    public void refund() {
        checkStatus(PaymentStatus.PAID);
        this.status = PaymentStatus.REFUNDED;
    }

    // 이미 끝난 결제를 다시 승인하거나 두 번 환불하지 못하게 막음
    private void checkStatus(PaymentStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("결제 상태가 " + expected + "가 아닙니다. 현재 상태: " + status);
        }
    }
}
