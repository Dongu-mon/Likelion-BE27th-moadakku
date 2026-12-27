package com.moadakku.payment.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

// 토스가 처리했는지 알 수 없는 경우 (시간 초과, 토스 서버 오류 등)
public class TossPaymentUnknownException extends ResponseStatusException {

    public TossPaymentUnknownException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "결제 결과를 확인하지 못했습니다. 잠시 후 다시 확인해 주세요.");
    }
}
