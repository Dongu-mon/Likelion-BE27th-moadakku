package com.moadakku.admin.controller;

import com.moadakku.admin.dto.AdminProductCreateRequest;
import com.moadakku.admin.dto.AdminProductResponse;
import com.moadakku.admin.dto.AdminUserStatusRequest;
import com.moadakku.admin.dto.AdminUserStatusResponse;
import com.moadakku.admin.service.AdminService;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.exception.InvalidProductImageException;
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

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminApiController {
    private final AdminService adminService;

    // 회원 상태 변경
    @PatchMapping("/users/{userId}/status")
    public AdminUserStatusResponse changeUserStatus(@PathVariable Integer userId,
                                                    @RequestBody AdminUserStatusRequest request) {
        return adminService.changeUserStatus(userId, request.status());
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



}
