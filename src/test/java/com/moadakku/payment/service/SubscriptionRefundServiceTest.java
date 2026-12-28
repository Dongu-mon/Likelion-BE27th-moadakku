package com.moadakku.payment.service;

import com.moadakku.payment.dto.PaymentRefundTarget;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 환불 버튼을 두 번 눌러도 토스에 취소를 한 번만 요청하는지 확인한다
class SubscriptionRefundServiceTest {

    private final TossPaymentClient toss = mock(TossPaymentClient.class);
    private final PaymentRecordService records = mock(PaymentRecordService.class);
    private final SubscriptionRefundService service = new SubscriptionRefundService(toss, records);

    @Test
    void 환불하는_중에_또_누르면_취소를_다시_요청하지_않는다() throws Exception {
        CountDownLatch requested = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        when(records.getRefundTarget(eq(7), eq(1), any())).thenReturn(new PaymentRefundTarget(1, "key-1", "order-1"));
        when(toss.cancel(anyString(), anyString())).thenAnswer(call -> {
            requested.countDown();
            finish.await(5, TimeUnit.SECONDS);
            return null;
        });

        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> service.refund(7, 1));
        assertThat(requested.await(5, TimeUnit.SECONDS)).isTrue();
        assertThatThrownBy(() -> service.refund(7, 1)).isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("환불을 처리하고 있습니다");
        finish.countDown();
        first.get(5, TimeUnit.SECONDS);

        verify(toss, times(1)).cancel("key-1", "회원 환불 신청");
        verify(records, times(1)).completeRefund(1, "회원 환불 신청");
    }
}
