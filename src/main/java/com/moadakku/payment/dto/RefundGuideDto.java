package com.moadakku.payment.dto;

// 화면에 보여줄 환불 안내 (denyReason이 null이면 환불 가능)
public record RefundGuideDto(Integer paymentId, String denyReason) {
}
