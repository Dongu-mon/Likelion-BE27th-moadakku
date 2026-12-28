package com.moadakku.payment.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.payment.enums.PaymentMethodStatus;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 자동결제에 쓰는 등록 카드
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "payment_method")
public class PaymentMethod extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 토스에 회원을 구분해서 알려 주는 값
    @Column(name = "customer_key", nullable = false, length = 50)
    private String customerKey;

    // 카드번호 대신 결제에 쓰는 값
    @Column(name = "billing_key", nullable = false, length = 200)
    private String billingKey;

    @Column(name = "card_company", length = 20)
    private String cardCompany;


    @Column(name = "card_number", length = 20)
    private String cardNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethodStatus status = PaymentMethodStatus.ACTIVE;

    public PaymentMethod(User user, String customerKey, String billingKey,
                         String cardCompany, String cardNumber) {
        this.user = user;
        this.customerKey = customerKey;
        this.billingKey = billingKey;
        this.cardCompany = cardCompany;
        this.cardNumber = cardNumber;
    }

    // 지난 결제가 참조하므로 행은 지우지 않고 상태만 바꿈
    public void deactivate() {
        this.status = PaymentMethodStatus.DELETED;
    }
}
