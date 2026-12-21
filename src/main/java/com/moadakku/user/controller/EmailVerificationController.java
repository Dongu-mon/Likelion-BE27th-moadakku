package com.moadakku.user.controller;

import com.moadakku.user.dto.EmailVerificationRequest;
import com.moadakku.user.dto.EmailVerificationResponse;
import com.moadakku.user.dto.EmailVerificationConfirmRequest;
import com.moadakku.user.dto.EmailVerificationConfirmResponse;
import com.moadakku.user.enums.EmailVerificationError;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.EmailVerificationException;
import com.moadakku.user.service.EmailVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/email-verifications")
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    // 회원가입 이메일 인증코드 발송
    @PostMapping
    public ResponseEntity<EmailVerificationResponse> sendVerificationCode(
        @Valid @RequestBody EmailVerificationRequest request
    ) {

        validatePurpose(request.purpose());

        return ResponseEntity.ok(
            emailVerificationService.sendVerificationCode(request)
        );
    }

    // 회원가입 이메일 인증코드 확인
    @PostMapping("/verify")
    public ResponseEntity<EmailVerificationConfirmResponse> confirmVerificationCode(
        @Valid @RequestBody EmailVerificationConfirmRequest request
    ) {

        validatePurpose(request.purpose());

        return ResponseEntity.ok(
            emailVerificationService.confirmVerificationCode(request)
        );
    }

    // 회원가입 인증 목적 확인
    private void validatePurpose(VerificationPurpose purpose) {

        if (purpose != VerificationPurpose.SIGNUP) {
            throw new EmailVerificationException(
                EmailVerificationError.INVALID_PURPOSE
            );
        }
    }
}
