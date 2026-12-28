package com.moadakku.payment.entity;

import com.moadakku.payment.enums.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    private final Payment payment = new Payment(null, null, "order-1", 2800, LocalDate.of(2026, 12, 27));

    @Test
    void 실패한_결제는_새_주문번호로_다시_시도해_성공할_수_있다() {
        payment.fail();
        payment.retry(null, "order-2");
        payment.approve("key", LocalDateTime.of(2026, 12, 27, 12, 0));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(payment.getOrderId()).isEqualTo("order-2");
        assertThat(payment.getPaymentKey()).isEqualTo("key");
    }

    @Test
    void 이미_성공한_결제는_다시_승인하거나_재시도할_수_없다() {
        payment.approve("key", LocalDateTime.now());

        assertThatThrownBy(() -> payment.approve("key2", LocalDateTime.now()))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> payment.retry(null, "order-2")).isInstanceOf(IllegalStateException.class);
        assertThat(payment.getPaymentKey()).isEqualTo("key");
    }

    @Test
    void 환불은_성공한_결제만_한_번_할_수_있다() {
        assertThatThrownBy(payment::refund).isInstanceOf(IllegalStateException.class);

        payment.approve("key", LocalDateTime.now());
        payment.refund();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThatThrownBy(payment::refund).isInstanceOf(IllegalStateException.class);
    }
}
