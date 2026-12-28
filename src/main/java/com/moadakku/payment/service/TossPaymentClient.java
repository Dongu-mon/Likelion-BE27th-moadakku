package com.moadakku.payment.service;

import com.moadakku.payment.dto.TossBillingKeyResponse;
import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.exception.TossPaymentUnknownException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// 토스페이먼츠 API 호출만 담당한다. DB 저장은 이 클래스를 쓰는 서비스에서 한다.
// 응답이 최대 60초 걸릴 수 있으니 트랜잭션(DB 잠금) 안에서 호출하지 않는다
@Slf4j
@Component
public class TossPaymentClient {

    // 4xx지만 앞선 요청이 이미 처리됐거나 처리 중일 수 있어서, 거절로 보면 안 되는 코드
    private static final Set<String> UNKNOWN_CODES = Set.of(
        "PROVIDER_ERROR",
        "IDEMPOTENT_REQUEST_PROCESSING",
        "ALREADY_PROCESSED_PAYMENT",
        "ALREADY_COMPLETED_PAYMENT",
        "ALREADY_PROCESSING_REQUEST",
        "DUPLICATED_ORDER_ID",
        "DUPLICATED_REQUEST",
        "FORBIDDEN_CONSECUTIVE_REQUEST",
        "ALREADY_CANCELED_PAYMENT",
        "ALREADY_REFUND_PAYMENT",
        "ALREADY_REFUNDING_PAYMENT"
    );

    private final String secretKey;
    private final RestClient restClient;

    @Autowired
    public TossPaymentClient(@Value("${app.payment.secret-key}") String secretKey,
                             @Value("${app.payment.base-url}") String baseUrl) {
        this(secretKey, createRestClient(baseUrl));
    }

    // 테스트에서 가짜 서버에 연결한 RestClient를 넣기 위한 생성자
    TossPaymentClient(String secretKey, RestClient restClient) {
        this.secretKey = secretKey;
        this.restClient = restClient;
    }

    // 카드 등록: 결제창이 준 authKey를 빌링키로 바꾼다
    public TossBillingKeyResponse issueBillingKey(String authKey, String customerKey) {
        TossBillingKeyResponse response = send(
            post("/v1/billing/authorizations/issue")
                .body(Map.of("authKey", authKey, "customerKey", customerKey)),
            TossBillingKeyResponse.class);

        if (response.billingKey() == null || !customerKey.equals(response.customerKey())) {
            throw new TossPaymentUnknownException();
        }
        return response;
    }

    // 빌링키로 결제 승인 (첫 결제, 정기결제, 재시도, 수동결제)
    public TossPaymentResponse approve(String billingKey, String customerKey,
                                       String orderId, String orderName, int amount) {
        TossPaymentResponse response = send(
            post("/v1/billing/{billingKey}", billingKey)
                // 같은 주문번호로 두 번 보내도 토스가 한 번만 결제하게 한다
                .header("Idempotency-Key", orderId)
                .body(Map.of(
                    "customerKey", customerKey,
                    "orderId", orderId,
                    "orderName", orderName,
                    "amount", amount)),
            TossPaymentResponse.class);

        // 우리가 요청한 주문번호와 금액으로 승인됐는지 확인
        if (!response.isDone() || response.paymentKey() == null || response.approvedAt() == null
            || !orderId.equals(response.orderId())
            || !Integer.valueOf(amount).equals(response.totalAmount())) {
            log.error("토스 승인 응답이 요청과 다릅니다. orderId={}, status={}, amount={}",
                orderId, response.status(), response.totalAmount());
            throw new TossPaymentUnknownException();
        }
        return response;
    }

    // 전액 환불
    public TossPaymentResponse cancel(String paymentKey, String cancelReason) {
        TossPaymentResponse response = send(
            post("/v1/payments/{paymentKey}/cancel", paymentKey)
                .body(Map.of("cancelReason", cancelReason)),
            TossPaymentResponse.class);

        if (!response.isCanceled() || !paymentKey.equals(response.paymentKey())) {
            throw new TossPaymentUnknownException();
        }
        return response;
    }

    // 결과를 모르는 결제 확인. 토스에 그 주문번호의 결제가 없으면 빈 값을 돌려준다
    public Optional<TossPaymentResponse> findByOrderId(String orderId) {
        try {
            return Optional.of(send(
                restClient.get()
                    .uri("/v1/payments/orders/{orderId}", orderId)
                    .headers(headers -> headers.setBasicAuth(requireSecretKey(), "")),
                TossPaymentResponse.class));
        } catch (TossPaymentRejectedException exception) {
            if ("NOT_FOUND_PAYMENT".equals(exception.getFailCode())) {
                return Optional.empty();
            }
            throw exception;
        }
    }

    // ---------- 아래는 이 클래스 안에서만 쓰는 메서드 ----------

    // 토스 인증은 Basic 방식: 시크릿 키가 아이디이고 비밀번호는 비운다
    private RestClient.RequestBodySpec post(String uri, Object... uriVariables) {
        return restClient.post()
            .uri(uri, uriVariables)
            .headers(headers -> headers.setBasicAuth(requireSecretKey(), ""))
            .contentType(MediaType.APPLICATION_JSON);
    }

    // 요청을 보내고, 실패하면 '확실한 거절'과 '결과를 모름'으로 나눈다.
    // 예외 메시지의 주소에 빌링키가 들어갈 수 있어서 원래 예외는 로그에 남기지 않는다
    private <T> T send(RestClient.RequestHeadersSpec<?> request, Class<T> responseType) {
        try {
            T response = request.retrieve().body(responseType);
            if (response == null) {
                throw new TossPaymentUnknownException();
            }
            return response;

        } catch (RestClientResponseException exception) {
            throw toPaymentException(exception);

        } catch (RestClientException exception) {
            // 연결 실패, 시간 초과, 읽을 수 없는 응답
            log.warn("토스 응답을 받지 못했습니다. cause={}", exception.getClass().getSimpleName());
            throw new TossPaymentUnknownException();
        }
    }

    private RuntimeException toPaymentException(RestClientResponseException exception) {
        int httpStatus = exception.getStatusCode().value();
        TossError error = readError(exception);
        log.warn("토스 요청이 실패했습니다. httpStatus={}, code={}", httpStatus, error.code());

        // 회원 카드가 아니라 우리 키 설정이 잘못된 것이라 결제 실패로 처리하면 안 된다
        if (httpStatus == 401) {
            return new IllegalStateException("토스 시크릿 키가 올바르지 않습니다.");
        }
        if (!exception.getStatusCode().is4xxClientError()
            || error.code() == null || UNKNOWN_CODES.contains(error.code())) {
            return new TossPaymentUnknownException();
        }
        return new TossPaymentRejectedException(error.code(), error.message());
    }

    private TossError readError(RestClientResponseException exception) {
        try {
            TossError error = exception.getResponseBodyAs(TossError.class);
            return error == null ? new TossError(null, null) : error;
        } catch (RuntimeException ignored) {
            return new TossError(null, null);
        }
    }

    private String requireSecretKey() {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException("토스 시크릿 키(TOSS_SECRET_KEY)가 설정되지 않았습니다.");
        }
        return secretKey;
    }

    private static RestClient createRestClient(String baseUrl) {
        HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

        // 토스 문서 기준 카드 승인이 최대 60초 걸려서 그보다 길게 기다린다
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(65));

        return RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(factory)
            .build();
    }

    private record TossError(String code, String message) {}
}
