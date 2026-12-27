package com.moadakku.payment.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.payment.dto.SubscriptionPaymentConfirmResponseDto;
import com.moadakku.payment.dto.SubscriptionPaymentRequestDto;
import com.moadakku.payment.dto.SubscriptionPaymentResponseDto;
import com.moadakku.payment.service.SubscriptionPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

// 구독 결제 API
@RestController
@RequestMapping("/api/me/subscription-payments")
public class SubscriptionPaymentController {

    private final SubscriptionPaymentService subscriptionPaymentService;

    public SubscriptionPaymentController(SubscriptionPaymentService subscriptionPaymentService) {
        this.subscriptionPaymentService = subscriptionPaymentService;
    }

    // 카드 등록 + 결제 대기 생성
    @PostMapping
    public ResponseEntity<SubscriptionPaymentResponseDto> requestPayment(
        @Valid @RequestBody SubscriptionPaymentRequestDto request,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(subscriptionPaymentService.requestPayment(user.getUserId(), request));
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
