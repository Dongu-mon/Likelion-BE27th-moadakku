package com.moadakku.payment.service;

import com.moadakku.payment.dto.PaymentCardDto;
import com.moadakku.payment.dto.PaymentCardRequestDto;
import com.moadakku.payment.dto.PaymentCharge;
import com.moadakku.payment.dto.SubscriptionPaymentConfirmResponseDto;
import com.moadakku.payment.dto.SubscriptionPaymentResponseDto;
import com.moadakku.payment.dto.TossBillingKeyResponse;
import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.exception.TossPaymentUnknownException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;


@Slf4j
@Service
public class SubscriptionPaymentService {

    private static final String ORDER_NAME = "모꾸 플러스 1개월";


    private static final int IN_PROGRESS_MINUTES = 2;


    private static final Set<String> NOT_PAID_STATUSES = Set.of("ABORTED", "EXPIRED", "CANCELED");

    private final TossPaymentClient tossPaymentClient;
    private final PaymentRecordService paymentRecordService;

    public SubscriptionPaymentService(TossPaymentClient tossPaymentClient,
                                      PaymentRecordService paymentRecordService) {
        this.tossPaymentClient = tossPaymentClient;
        this.paymentRecordService = paymentRecordService;
    }


    // 카드만 등록하고, 결제는 확인 화면에서 따로 요청
    public PaymentCardDto registerCard(Integer userId, PaymentCardRequestDto request) {
        paymentRecordService.checkSubscribable(userId).ifPresent(this::settlePreviousPayment);

        TossBillingKeyResponse billing =
            tossPaymentClient.issueBillingKey(request.authKey(), request.customerKey());
        return paymentRecordService.saveCard(userId, billing);
    }


    public SubscriptionPaymentResponseDto requestPayment(Integer userId) {
        paymentRecordService.checkSubscribable(userId).ifPresent(this::settlePreviousPayment);
        return paymentRecordService.createFirstPayment(userId);
    }


    public SubscriptionPaymentConfirmResponseDto confirmPayment(Integer userId, Integer paymentId) {
        PaymentCharge charge = paymentRecordService.getCharge(userId, paymentId);
        if (charge.status() == PaymentStatus.PAID) {
            return paymentRecordService.getResult(userId, paymentId);
        }
        if (charge.status() != PaymentStatus.READY) {
            throw conflict("이미 끝난 결제입니다. 다시 결제해 주세요.");
        }
        return complete(charge, approve(charge));
    }


    public SubscriptionPaymentConfirmResponseDto payManually(Integer userId) {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        Integer subscriptionId = paymentRecordService.getGraceSubscriptionId(userId, now);

        return payRenewal(subscriptionId, now)
            .orElseThrow(() -> conflict("이미 결제됐거나 결제가 진행 중입니다. 잠시 후 새로고침해 주세요."));
    }


    public Optional<SubscriptionPaymentConfirmResponseDto> payRenewal(Integer subscriptionId, LocalDateTime now) {
        // 결과를 모르는 결제가 있으면 토스에 조회해서 먼저 끝낸다 (결제됐으면 구독에 반영, 아니면 실패 처리)
        Optional<PaymentCharge> unfinished = paymentRecordService.findUnfinishedPayment(subscriptionId);
        if (unfinished.isPresent()) {
            if (isInProgress(unfinished.get())) {
                return Optional.empty();
            }
            Optional<SubscriptionPaymentConfirmResponseDto> settled = settle(unfinished.get());
            if (settled.isPresent()) {
                return settled;
            }
        }

        Optional<PaymentCharge> started = paymentRecordService.startRenewal(subscriptionId, now);
        if (started.isEmpty()) {
            if (unfinished.isPresent()) {
                // 유예 마지막 결제가 실패로 확인됐고 유예 기간도 끝났으면 다음 자정을 기다리지 않고 바로 만료한다
                paymentRecordService.expireIfOverdue(subscriptionId, now);
            }
            return Optional.empty();
        }
        PaymentCharge charge = started.get();
        TossPaymentResponse approved;
        try {
            approved = approve(charge);
        } catch (TossPaymentRejectedException exception) {
            paymentRecordService.startGrace(subscriptionId, charge.paymentId(), exception.getReason(), now);
            throw exception;
        }
        return Optional.of(complete(charge, approved));
    }



    private TossPaymentResponse approve(PaymentCharge charge) {
        try {
            return tossPaymentClient.approve(charge.billingKey(), charge.customerKey(),
                charge.orderId(), ORDER_NAME, charge.amount());

        } catch (TossPaymentRejectedException exception) {
            paymentRecordService.failPayment(charge.paymentId(), charge.orderId(),
                exception.getReason(), exception.getFailCode());
            throw exception;

        } catch (TossPaymentUnknownException exception) {

            TossPaymentResponse found = findPaid(charge).orElseThrow(() -> exception);
            log.info("승인 응답을 받지 못했지만 조회로 결제를 확인했습니다. paymentId={}", charge.paymentId());
            return found;
        }
    }


    private Optional<TossPaymentResponse> findPaid(PaymentCharge charge) {
        Optional<TossPaymentResponse> found;
        try {
            found = tossPaymentClient.findByOrderId(charge.orderId());
        } catch (TossPaymentRejectedException exception) {

            throw new TossPaymentUnknownException();
        }
        if (found.isEmpty()) {
            return Optional.empty();
        }

        TossPaymentResponse payment = found.get();
        if (NOT_PAID_STATUSES.contains(payment.status())) {
            String reason = "결제가 승인되지 않았습니다.";
            paymentRecordService.failPayment(charge.paymentId(), charge.orderId(), reason, payment.status());
            throw new TossPaymentRejectedException(payment.status(), reason);
        }
        if (!payment.isDone() || !charge.amount().equals(payment.totalAmount())) {
            throw new TossPaymentUnknownException();
        }
        return found;
    }


    private SubscriptionPaymentConfirmResponseDto complete(PaymentCharge charge, TossPaymentResponse approved) {
        try {
            return paymentRecordService.completePayment(charge.paymentId(), approved);

        } catch (ResponseStatusException exception) {
            log.error("결제됐지만 구독에 반영할 수 없어 취소합니다. paymentId={}, reason={}",
                charge.paymentId(), exception.getReason());
            String reason = "구독에 반영할 수 없어 결제를 취소했습니다.";
            tossPaymentClient.cancel(approved.paymentKey(), reason);
            paymentRecordService.failPayment(charge.paymentId(), charge.orderId(), reason, null);
            throw conflict(reason);
        }
    }


    private void settlePreviousPayment(PaymentCharge previous) {
        if (isInProgress(previous)) {
            throw conflict("결제가 진행 중입니다. 잠시 후 다시 시도해 주세요.");
        }
        if (settle(previous).isPresent()) {
            throw conflict("이전 결제가 완료되어 구독이 시작되었습니다.");
        }
    }


    private Optional<SubscriptionPaymentConfirmResponseDto> settle(PaymentCharge charge) {
        Optional<TossPaymentResponse> paid;
        try {
            paid = findPaid(charge);
        } catch (TossPaymentRejectedException exception) {
            return Optional.empty();
        }

        if (paid.isPresent()) {
            return Optional.of(complete(charge, paid.get()));
        }
        paymentRecordService.failPayment(charge.paymentId(), charge.orderId(), "결제를 끝내지 않았습니다.", null);
        return Optional.empty();
    }

    private boolean isInProgress(PaymentCharge charge) {
        return charge.updatedAt().isAfter(LocalDateTime.now().minusMinutes(IN_PROGRESS_MINUTES));
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
