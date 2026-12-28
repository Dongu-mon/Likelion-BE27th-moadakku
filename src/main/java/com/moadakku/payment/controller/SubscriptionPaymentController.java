package com.moadakku.payment.controller;

import com.moadakku.comment.dto.PageResponseDto;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.payment.dto.PaymentCardDto;
import com.moadakku.payment.dto.PaymentCardRequestDto;
import com.moadakku.payment.dto.SubscriptionPaymentConfirmResponseDto;
import com.moadakku.payment.dto.SubscriptionPaymentHistoryDto;
import com.moadakku.payment.dto.SubscriptionPaymentResponseDto;
import com.moadakku.payment.dto.SubscriptionRefundResponseDto;
import com.moadakku.payment.service.PaymentRecordService;
import com.moadakku.payment.service.SubscriptionPaymentService;
import com.moadakku.payment.service.SubscriptionRefundService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

// 구독 결제 API
@RestController
@RequestMapping("/api/me/subscription-payments")
public class SubscriptionPaymentController {

    private static final int MAX_PAGE_SIZE = 100;

    private final SubscriptionPaymentService subscriptionPaymentService;
    private final SubscriptionRefundService subscriptionRefundService;
    private final PaymentRecordService paymentRecordService;

    public SubscriptionPaymentController(SubscriptionPaymentService subscriptionPaymentService,
                                         SubscriptionRefundService subscriptionRefundService,
                                         PaymentRecordService paymentRecordService) {
        this.subscriptionPaymentService = subscriptionPaymentService;
        this.subscriptionRefundService = subscriptionRefundService;
        this.paymentRecordService = paymentRecordService;
    }

    // 내 결제·환불 내역
    @GetMapping
    public ResponseEntity<PageResponseDto<SubscriptionPaymentHistoryDto>> getPayments(
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "size", defaultValue = "20") int size,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "page는 0 이상, size는 1~" + MAX_PAGE_SIZE + " 사이로 입력하세요.");
        }
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        return ResponseEntity.ok(PageResponseDto.from(
            paymentRecordService.getPayments(user.getUserId(), page, size, now)));
    }

    // 카드 등록 (결제는 하지 않음)
    @PostMapping("/card")
    public ResponseEntity<PaymentCardDto> registerCard(
        @Valid @RequestBody PaymentCardRequestDto request,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(subscriptionPaymentService.registerCard(user.getUserId(), request));
    }

    // 등록한 카드로 결제 대기 생성
    @PostMapping
    public ResponseEntity<SubscriptionPaymentResponseDto> requestPayment(@AuthenticationPrincipal UserPrincipal user) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(subscriptionPaymentService.requestPayment(user.getUserId()));
    }

    // 결제 승인 + 구독 시작
    @PostMapping("/{paymentId}/confirm")
    public ResponseEntity<SubscriptionPaymentConfirmResponseDto> confirmPayment(
        @PathVariable("paymentId") Integer paymentId,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        return ResponseEntity.ok(subscriptionPaymentService.confirmPayment(user.getUserId(), paymentId));
    }

    // 유예 중 수동결제
    @PostMapping("/manual")
    public ResponseEntity<SubscriptionPaymentConfirmResponseDto> payManually(@AuthenticationPrincipal UserPrincipal user) {
        return ResponseEntity.ok(subscriptionPaymentService.payManually(user.getUserId()));
    }

    // 환불
    @PostMapping("/{paymentId}/refund")
    public ResponseEntity<SubscriptionRefundResponseDto> refund(
        @PathVariable("paymentId") Integer paymentId,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        return ResponseEntity.ok(subscriptionRefundService.refund(user.getUserId(), paymentId));
    }


    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleStatus(ResponseStatusException exception) {
        String message = exception.getReason() != null ? exception.getReason() : "요청을 처리하지 못했습니다.";
        return ResponseEntity.status(exception.getStatusCode()).body(Map.of("message", message));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
            .findFirst().map(FieldError::getDefaultMessage).orElse("입력값을 확인해 주세요.");
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
