package com.moadakku.payment.service;

import com.moadakku.payment.dto.*;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.exception.TossPaymentUnknownException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

// 토스와 DB를 가짜로 바꾸고, 성공·거절·응답 없음마다 알맞은 순서로 처리하는지 확인한다
class SubscriptionPaymentServiceTest {

    private static final TossPaymentResponse PAID = toss("DONE", 2800);
    private static final SubscriptionPaymentConfirmResponseDto RESULT =
        new SubscriptionPaymentConfirmResponseDto(1, PaymentStatus.PAID, OffsetDateTime.now());

    private final TossPaymentClient toss = mock(TossPaymentClient.class);
    private final PaymentRecordService records = mock(PaymentRecordService.class);
    private final SubscriptionPaymentService service = new SubscriptionPaymentService(toss, records);

    @BeforeEach
    void setUp() {
        when(records.getCharge(7, 1)).thenReturn(charge(PaymentStatus.READY, LocalDateTime.now()));
    }

    @Test
    void 승인되면_결과를_저장한다() {
        whenApprove().thenReturn(PAID);
        when(records.completePayment(1, PAID)).thenReturn(RESULT);

        assertThat(service.confirmPayment(7, 1)).isEqualTo(RESULT);
        verify(toss).approve("billing-1", "customer-1", "order-1", "모꾸 플러스 1개월", 2800);
    }

    @Test
    void 이미_성공한_결제는_토스를_다시_부르지_않는다() {
        when(records.getCharge(7, 1)).thenReturn(charge(PaymentStatus.PAID, LocalDateTime.now()));
        when(records.getResult(7, 1)).thenReturn(RESULT);

        assertThat(service.confirmPayment(7, 1)).isEqualTo(RESULT);
        verifyNoInteractions(toss);
    }

    @Test
    void 카드가_거절되면_실패로_저장한다() {
        whenApprove().thenThrow(new TossPaymentRejectedException("REJECT_CARD_PAYMENT", "한도 초과"));

        assertThatThrownBy(() -> service.confirmPayment(7, 1)).isInstanceOf(TossPaymentRejectedException.class);
        verify(records).failPayment(1, "order-1", "한도 초과", "REJECT_CARD_PAYMENT");
    }

    @Test
    void 응답을_못_받아도_조회해서_결제됐으면_구독을_시작한다() {
        whenApprove().thenThrow(new TossPaymentUnknownException());
        when(toss.findByOrderId("order-1")).thenReturn(Optional.of(PAID));
        when(records.completePayment(1, PAID)).thenReturn(RESULT);

        assertThat(service.confirmPayment(7, 1)).isEqualTo(RESULT);
    }

    @Test
    void 조회해도_결과를_모르면_실패로_바꾸지_않는다() {
        whenApprove().thenThrow(new TossPaymentUnknownException());
        when(toss.findByOrderId("order-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmPayment(7, 1)).isInstanceOf(TossPaymentUnknownException.class);
        verify(records, never()).failPayment(any(), any(), any(), any());
    }

    @Test
    void 조회가_거절되면_결제_실패로_보지_않는다() {
        whenApprove().thenThrow(new TossPaymentUnknownException());
        when(toss.findByOrderId("order-1")).thenThrow(new TossPaymentRejectedException("FORBIDDEN_REQUEST", "거절"));

        assertThatThrownBy(() -> service.confirmPayment(7, 1)).isInstanceOf(TossPaymentUnknownException.class);
        verify(records, never()).failPayment(any(), any(), any(), any());
    }

    @Test
    void 조회한_금액이_다르면_구독을_시작하지_않는다() {
        whenApprove().thenThrow(new TossPaymentUnknownException());
        when(toss.findByOrderId("order-1")).thenReturn(Optional.of(toss("DONE", 100)));

        assertThatThrownBy(() -> service.confirmPayment(7, 1)).isInstanceOf(TossPaymentUnknownException.class);
        verify(records, never()).completePayment(any(), any());
    }

    @Test
    void 결제됐는데_구독을_시작할_수_없으면_결제를_취소한다() {
        whenApprove().thenReturn(PAID);
        when(records.completePayment(1, PAID))
            .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "이미 활성화된 구독입니다."));

        assertConflict(() -> service.confirmPayment(7, 1));
        verify(toss).cancel(eq("payment-1"), anyString());
        verify(records).failPayment(eq(1), eq("order-1"), anyString(), isNull());
    }

    @Test
    void DB_오류면_결제를_취소하지_않고_다시_확인할_수_있게_둔다() {
        whenApprove().thenReturn(PAID);
        when(records.completePayment(1, PAID)).thenThrow(new IllegalStateException("DB 연결 끊김"));

        assertThatThrownBy(() -> service.confirmPayment(7, 1)).isInstanceOf(IllegalStateException.class);
        verify(toss, never()).cancel(any(), any());
        verify(records, never()).failPayment(any(), any(), any(), any());
    }

    @Test
    void 방금_시작한_결제가_있으면_새로_결제하지_않는다() {
        previousPayment(LocalDateTime.now());

        assertConflict(this::request);
        verifyNoInteractions(toss);
    }

    @Test
    void 끝내지_않은_이전_결제는_토스에_없을_때만_실패로_정리하고_새로_결제한다() {
        previousPayment(LocalDateTime.now().minusMinutes(10));
        when(toss.findByOrderId("order-1")).thenReturn(Optional.empty());

        request();

        verify(records).failPayment(eq(1), eq("order-1"), anyString(), isNull());
        verify(records).createFirstPayment(7);
    }

    @Test
    void 카드를_등록해도_결제는_시작하지_않는다() {
        service.registerCard(7, new PaymentCardRequestDto("auth-1", "customer-2"));

        verify(toss).issueBillingKey("auth-1", "customer-2");
        verify(records).saveCard(eq(7), any());
        verify(records, never()).createFirstPayment(any());
        verifyNoMoreInteractions(toss);
    }

    @Test
    void 이전_결제가_사실은_성공했으면_구독을_시작하고_새로_결제하지_않는다() {
        previousPayment(LocalDateTime.now().minusMinutes(10));
        when(toss.findByOrderId("order-1")).thenReturn(Optional.of(PAID));
        when(records.completePayment(1, PAID)).thenReturn(RESULT);

        assertConflict(this::request);
        verify(records).completePayment(1, PAID);
        verify(records, never()).createFirstPayment(any());
    }

    private void request() {
        service.requestPayment(7);
    }

    private void previousPayment(LocalDateTime updatedAt) {
        when(records.checkSubscribable(7)).thenReturn(Optional.of(charge(PaymentStatus.READY, updatedAt)));
    }

    private org.mockito.stubbing.OngoingStubbing<TossPaymentResponse> whenApprove() {
        return when(toss.approve(anyString(), anyString(), anyString(), anyString(), anyInt()));
    }

    private void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ResponseStatusException.class,
            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    private static PaymentCharge charge(PaymentStatus status, LocalDateTime updatedAt) {
        return new PaymentCharge(1, status, "order-1", 2800, "billing-1", "customer-1", updatedAt);
    }

    private static TossPaymentResponse toss(String status, int amount) {
        return new TossPaymentResponse("payment-1", "order-1", status, amount, OffsetDateTime.now());
    }
}
