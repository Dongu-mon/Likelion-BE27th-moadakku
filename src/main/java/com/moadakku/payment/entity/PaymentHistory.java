package com.moadakku.payment.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.payment.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "payment_history")
public class PaymentHistory extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false)
    private Integer amount;

    // 실패, 환불 사유
    @Column(length = 255)
    private String content;

    // 토스 실패 코드
    @Column(name = "fail_code", length = 50)
    private String failCode;

    // 결제 성공
    public PaymentHistory(Payment payment) {
        this(payment, null, null);
    }

    // 결제 실패(실패 코드 있음)나 환불(실패 코드 없음)
    public PaymentHistory(Payment payment, String content, String failCode) {
        this.payment = payment;
        this.status = payment.getStatus();
        this.amount = payment.getAmount();
        this.content = content;
        this.failCode = failCode;
    }
}
