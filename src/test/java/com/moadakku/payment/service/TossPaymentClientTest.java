package com.moadakku.payment.service;

import com.moadakku.payment.dto.TossBillingKeyResponse;
import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.exception.TossPaymentUnknownException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

// 실제 토스 대신 가짜 서버로 요청 모양과 응답 처리를 확인한다
class TossPaymentClientTest {

    private static final String BASE_URL = "https://toss.test";
    private static final String APPROVE_URL = BASE_URL + "/v1/billing/billing-1";
    private static final String ORDER_URL = BASE_URL + "/v1/payments/orders/order-1";

    private MockRestServiceServer server;
    private TossPaymentClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new TossPaymentClient("test-secret", builder.build());
    }

    @Test
    void authKey로_빌링키를_발급받는다() {
        server.expect(requestTo(BASE_URL + "/v1/billing/authorizations/issue"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""
                {"authKey": "auth-1", "customerKey": "customer-1"}
                """))
            .andRespond(withSuccess("""
                {"mId": "tosspayments", "customerKey": "customer-1", "billingKey": "billing-1",
                 "card": {"issuerCode": "11", "number": "43301234****123*", "cardType": "신용"}}
                """, MediaType.APPLICATION_JSON));

        TossBillingKeyResponse response = client.issueBillingKey("auth-1", "customer-1");

        assertThat(response.billingKey()).isEqualTo("billing-1");
        assertThat(response.card().issuerCode()).isEqualTo("11");
        assertThat(response.card().number()).isEqualTo("43301234****123*");
        server.verify();
    }

    @Test
    void 결제를_승인하고_승인_일시를_한국_시간으로_읽는다() {
        server.expect(requestTo(APPROVE_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Basic dGVzdC1zZWNyZXQ6"))   // "test-secret:"을 Base64로 바꾼 값
            .andExpect(header("Idempotency-Key", "order-1"))
            .andExpect(content().json("""
                {"customerKey": "customer-1", "orderId": "order-1", "orderName": "모꾸 플러스", "amount": 2800}
                """))
            .andRespond(withSuccess(payment("DONE", 2800), MediaType.APPLICATION_JSON));

        TossPaymentResponse response = approve();

        assertThat(response.paymentKey()).isEqualTo("payment-1");
        assertThat(response.approvedAtInSeoul()).isEqualTo(LocalDateTime.of(2026, 12, 27, 10, 0));
        server.verify();
    }

    @Test
    void 카드가_거절되면_실패_코드와_사유를_알려준다() {
        respondError(HttpStatus.FORBIDDEN, "REJECT_CARD_PAYMENT");

        assertThatThrownBy(this::approve)
            .isInstanceOfSatisfying(TossPaymentRejectedException.class, exception -> {
                assertThat(exception.getFailCode()).isEqualTo("REJECT_CARD_PAYMENT");
                assertThat(exception.getReason()).isEqualTo("실패 사유");
            });
    }

    @ParameterizedTest
    @CsvSource({
        "INTERNAL_SERVER_ERROR, FAILED_INTERNAL_SYSTEM_PROCESSING",
        "BAD_REQUEST, PROVIDER_ERROR",
        "BAD_REQUEST, DUPLICATED_ORDER_ID",
        "CONFLICT, IDEMPOTENT_REQUEST_PROCESSING"
    })
    void 이미_처리됐을_수_있는_오류는_거절로_보지_않는다(HttpStatus status, String code) {
        respondError(status, code);

        assertThatThrownBy(this::approve).isInstanceOf(TossPaymentUnknownException.class);
    }

    @Test
    void 응답이_끊기면_결과를_모르는_것으로_처리하고_빌링키를_노출하지_않는다() {
        server.expect(requestTo(APPROVE_URL)).andRespond(withException(new IOException("timeout")));

        assertThatThrownBy(this::approve)
            .isInstanceOf(TossPaymentUnknownException.class)
            .hasNoCause()
            .hasMessageNotContaining("billing-1");
    }

    @Test
    void 승인_금액이_요청과_다르면_성공으로_보지_않는다() {
        server.expect(requestTo(APPROVE_URL))
            .andRespond(withSuccess(payment("DONE", 100), MediaType.APPLICATION_JSON));

        assertThatThrownBy(this::approve).isInstanceOf(TossPaymentUnknownException.class);
    }

    @Test
    void 결제를_전액_취소한다() {
        server.expect(requestTo(BASE_URL + "/v1/payments/payment-1/cancel"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""
                {"cancelReason": "고객 환불 요청"}
                """))
            .andRespond(withSuccess(payment("CANCELED", 2800), MediaType.APPLICATION_JSON));

        assertThat(client.cancel("payment-1", "고객 환불 요청").isCanceled()).isTrue();
        server.verify();
    }

    @Test
    void 주문번호로_결제를_조회한다() {
        server.expect(requestTo(ORDER_URL))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(payment("DONE", 2800), MediaType.APPLICATION_JSON));

        assertThat(client.findByOrderId("order-1")).get()
            .extracting(TossPaymentResponse::isDone).isEqualTo(true);
    }

    @Test
    void 토스에_없는_주문번호면_빈_값을_돌려준다() {
        server.expect(requestTo(ORDER_URL))
            .andRespond(withStatus(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body(error("NOT_FOUND_PAYMENT")));

        assertThat(client.findByOrderId("order-1")).isEmpty();
    }

    @Test
    void 시크릿_키가_없거나_틀리면_결제_실패가_아니라_설정_오류로_처리한다() {
        TossPaymentClient noKeyClient = new TossPaymentClient("", RestClient.create(BASE_URL));
        assertThatThrownBy(() -> noKeyClient.findByOrderId("order-1")).isInstanceOf(IllegalStateException.class);

        respondError(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED_KEY");
        assertThatThrownBy(this::approve).isInstanceOf(IllegalStateException.class);
    }

    private TossPaymentResponse approve() {
        return client.approve("billing-1", "customer-1", "order-1", "모꾸 플러스", 2800);
    }

    private void respondError(HttpStatus status, String code) {
        server.expect(requestTo(APPROVE_URL))
            .andRespond(withStatus(status).contentType(MediaType.APPLICATION_JSON).body(error(code)));
    }

    private String error(String code) {
        return """
            {"code": "%s", "message": "실패 사유"}
            """.formatted(code);
    }

    private String payment(String status, int amount) {
        return """
            {"paymentKey": "payment-1", "orderId": "order-1", "status": "%s", "totalAmount": %d,
             "approvedAt": "2026-12-27T10:00:00+09:00", "method": "카드"}
            """.formatted(status, amount);
    }
}
