package com.moadakku.admin.controller;

import com.moadakku.admin.dto.*;
import com.moadakku.admin.enums.AutoTagTargetType;
import com.moadakku.admin.service.AdminBillingService;
import com.moadakku.admin.service.AdminService;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.exception.InvalidProductImageException;
import com.moadakku.admin.dto.AdminReportHandleRequest;
import com.moadakku.admin.dto.AdminReportHandleResponse;
import com.moadakku.admin.dto.AdminReportResponse;
import com.moadakku.report.enums.ReportStatus;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.admin.service.AdminReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.moadakku.comment.dto.PageResponseDto;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminApiController {
    private final AdminBillingService adminBillingService;
    private final AdminService adminService;
    private final AdminReportService adminReportService;

    // 회원 상태 변경
    @PatchMapping("/users/{userId}/status")
    public AdminUserStatusResponse changeUserStatus(@PathVariable Integer userId,
                                                    @RequestBody AdminUserStatusRequest request) {
        return adminService.changeUserStatus(userId, request.status());
    }

    // 관리자 상품 목록. source=USER면 회원이 등록한 문구만
    @GetMapping("/products")
    public PageResponseDto<AdminProductResponse> getProducts(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String source,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
        return PageResponseDto.from(adminService.getProducts(keyword, category, source, page, size));
    }


    // 상품 직접 등록
    @PostMapping(value = "/products", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminProductResponse> createProduct(
        @Valid @ModelAttribute AdminProductCreateRequest request,
        @AuthenticationPrincipal UserPrincipal principal) {
        AdminProductResponse body = adminService.createProduct(request, principal.getUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    // 에러 응답
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
            .findFirst().map(FieldError::getDefaultMessage).orElse("입력한 내용을 다시 확인해 주세요.");
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    @ExceptionHandler(InvalidProductImageException.class)
    public ResponseEntity<Map<String, String>> handleImage(InvalidProductImageException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleStatus(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
            .body(Map.of("message", e.getReason() != null ? e.getReason() : "요청을 처리하지 못했어요."));
    }

    // 상품 정보 수정
    @PatchMapping(value = "/products/{productId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminProductResponse updateProduct(@PathVariable Integer productId,
                                              @Valid @ModelAttribute AdminProductUpdateRequest request) {
        return adminService.updateProduct(productId, request);
    }

    // 상품 삭제 (숨김 처리)
    @DeleteMapping("/products/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Integer productId) {
        adminService.deleteProduct(productId);
        return ResponseEntity.noContent().build();
    }

    // 태그 검수 대상 조회
    @GetMapping("/auto-tags/{targetType}/{targetId}")
    public AutoTagResponse getAutoTags(@PathVariable AutoTagTargetType targetType,
                                       @PathVariable Integer targetId) {
        return adminService.getAutoTags(targetType, targetId);
    }

    // 태그 검수 수정 (전체 교체)
    @PatchMapping("/auto-tags/{targetType}/{targetId}")
    public AutoTagResponse updateAutoTags(@PathVariable AutoTagTargetType targetType,
                                          @PathVariable Integer targetId,
                                          @Valid @RequestBody AutoTagUpdateRequest request) {
        return adminService.updateAutoTags(targetType, targetId, request);
    }


    // 관리자 구독 내역 조회 (조회 전용)
    @GetMapping("/subscriptions")
    public PageResponseDto<AdminSubscriptionResponse> getSubscriptions(
        @RequestParam(required = false) Integer userId,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
        return PageResponseDto.from(adminBillingService.getSubscriptions(status, userId, null, page, size));
    }

    // 관리자 결제 내역 조회 (조회 전용, 결제키·카드 정보 비노출)
    @GetMapping("/subscription-payments")
    public PageResponseDto<AdminPaymentResponse> getPayments(
        @RequestParam(required = false) Integer userId,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
        return PageResponseDto.from(adminBillingService.getPayments(status, null, userId, null, null, null, page, size));
    }

    // 관리자 신고 내역 조회
    @GetMapping("/reports")
    public PageResponseDto<AdminReportResponse> getReports(
        @RequestParam(required = false) ReportTargetType targetType,
        @RequestParam(required = false) ReportStatus status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
        return PageResponseDto.from(adminReportService.getReports(targetType, status, page, size));
    }

    // 관리자 신고 내역 처리
    @PatchMapping("/reports/{reportId}")
    public AdminReportHandleResponse handleReport(@PathVariable Integer reportId,
                                                  @Valid @RequestBody AdminReportHandleRequest request,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return adminReportService.handle(reportId, request, principal.getUserId());
    }


}
