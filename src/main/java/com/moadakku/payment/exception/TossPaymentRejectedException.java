package com.moadakku.payment.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

// 토스가 요청을 확실히 거절한 경우 (한도 초과, 정지된 카드 등) 결제 실패로 처리해도 됨
@Getter
public class TossPaymentRejectedException extends ResponseStatusException {

    // payment_history.fail_code에 남길 토스 실패 코드
    private final String failCode;

    public TossPaymentRejectedException(String failCode, String message) {
        super(HttpStatus.BAD_REQUEST, message);
        this.failCode = failCode;
    }
}
