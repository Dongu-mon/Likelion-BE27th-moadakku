package com.moadakku.payment.service;

import com.moadakku.payment.dto.PaymentRefundTarget;
import com.moadakku.payment.dto.SubscriptionRefundResponseDto;
import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.exception.TossPaymentUnknownException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// 환불: 조건 확인 → 토스 취소 → DB 저장
@Slf4j
@Service
public class SubscriptionRefundService {

    private static final String REFUND_REASON = "회원 환불 신청";

    // 환불 버튼을 두 번 눌러도 취소를 한 번만 요청하기 위한 결제 ID 목록
    private final Set<Integer> refundingIds = ConcurrentHashMap.newKeySet();

    private final TossPaymentClient tossPaymentClient;
    private final PaymentRecordService paymentRecordService;

    public SubscriptionRefundService(TossPaymentClient tossPaymentClient,
                                     PaymentRecordService paymentRecordService) {
        this.tossPaymentClient = tossPaymentClient;
        this.paymentRecordService = paymentRecordService;
    }

    public SubscriptionRefundResponseDto refund(Integer userId, Integer paymentId) {
        if (!refundingIds.add(paymentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "환불을 처리하고 있습니다. 잠시만 기다려 주세요.");
        }
        try {
            LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
            PaymentRefundTarget target = paymentRecordService.getRefundTarget(userId, paymentId, now);
            cancel(target);
            return paymentRecordService.completeRefund(paymentId, REFUND_REASON);
        } finally {
            refundingIds.remove(paymentId);
        }
    }

    private void cancel(PaymentRefundTarget target) {
        try {
            tossPaymentClient.cancel(target.paymentKey(), REFUND_REASON);
        } catch (TossPaymentUnknownException exception) {
            // 이미 취소됐을 수 있어서 토스에 확인
            if (!isCanceled(target)) {
                log.error("환불 결과를 확인하지 못했습니다. paymentId={}", target.paymentId());
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "환불 결과를 확인하지 못했습니다. 잠시 후 다시 시도해 주세요.");
            }
        }
    }

    private boolean isCanceled(PaymentRefundTarget target) {
        try {
            return tossPaymentClient.findByOrderId(target.orderId())
                .filter(payment -> target.paymentKey().equals(payment.paymentKey()))
                .filter(TossPaymentResponse::isCanceled)
                .isPresent();
        } catch (TossPaymentRejectedException | TossPaymentUnknownException exception) {
            return false;
        }
    }
}
