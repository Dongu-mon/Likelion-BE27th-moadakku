package com.moadakku.user.controller;

import com.moadakku.user.dto.AccountRecoveryRequestDto.*;
import com.moadakku.user.dto.EmailVerificationConfirmResponse;
import com.moadakku.user.dto.EmailVerificationResponse;
import com.moadakku.user.dto.LoginIdRecoveryResponse;
import com.moadakku.user.service.AccountRecoveryService;
import com.moadakku.user.service.AccountRecoveryService.PasswordResetGrant;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AccountRecoveryController {

    private static final String PASSWORD_RESET_GRANT = "PASSWORD_RESET_GRANT";

    private final AccountRecoveryService accountRecoveryService;

    @PostMapping("/login-id-recovery/requests")
    public ResponseEntity<EmailVerificationResponse> requestLoginId(
            @Valid @RequestBody FindIdRequest request) {
        return ResponseEntity.ok(accountRecoveryService.requestLoginId(request));
    }

    @PostMapping("/login-id-recovery/verify")
    public ResponseEntity<LoginIdRecoveryResponse> verifyLoginId(
            @Valid @RequestBody FindIdVerifyRequest request) {
        return ResponseEntity.ok(accountRecoveryService.verifyLoginId(request));
    }

    @PostMapping("/password-resets/requests")
    public ResponseEntity<EmailVerificationResponse> requestPasswordReset(
            @Valid @RequestBody PasswordResetRequest request,
            HttpServletRequest httpRequest) {

        EmailVerificationResponse response =
            accountRecoveryService.requestPasswordReset(request);

        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.removeAttribute(PASSWORD_RESET_GRANT);
        }

        return ResponseEntity.ok(response);
    }

    @PostMapping("/password-resets/verify")
    public ResponseEntity<EmailVerificationConfirmResponse> verifyPasswordReset(
            @Valid @RequestBody PasswordResetVerifyRequest request,
            HttpServletRequest httpRequest) {

        PasswordResetGrant grant = accountRecoveryService.verifyPasswordReset(request);
        httpRequest.getSession(true).setAttribute(PASSWORD_RESET_GRANT, grant);

        return ResponseEntity.ok(
            new EmailVerificationConfirmResponse(true, grant.verificationId())
        );
    }

    @PostMapping("/password-resets/confirm")
    public ResponseEntity<Void> confirmPasswordReset(
            @Valid @RequestBody PasswordResetConfirmRequest request,
            HttpServletRequest httpRequest) {

        HttpSession session = httpRequest.getSession(false);
        Object saved = session == null ? null : session.getAttribute(PASSWORD_RESET_GRANT);

        PasswordResetGrant grant =
            saved instanceof PasswordResetGrant value ? value : null;

        accountRecoveryService.confirmPasswordReset(request, grant);

        if (session != null) {
            session.removeAttribute(PASSWORD_RESET_GRANT);
        }

        return ResponseEntity.noContent().build();
    }
}
