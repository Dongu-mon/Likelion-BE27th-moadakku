package com.moadakku.payment.dto;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

// 토스 결제 응답(승인, 취소, 조회) 중 우리가 쓰는 값
public record TossPaymentResponse(
    String paymentKey,
    String orderId,
    String status,
    Integer totalAmount,
    OffsetDateTime approvedAt
) {
    // 결제 승인 완료
    public boolean isDone() {
        return "DONE".equals(status);
    }

    // 전액 취소 완료
    public boolean isCanceled() {
        return "CANCELED".equals(status);
    }

    // DB에 저장할 한국 시간 기준 승인 일시
    public LocalDateTime approvedAtInSeoul() {
        return approvedAt == null ? null
            : approvedAt.atZoneSameInstant(ZoneId.of("Asia/Seoul")).toLocalDateTime();
    }
}
