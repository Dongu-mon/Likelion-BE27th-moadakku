package com.moadakku.user.exception;

import com.moadakku.user.controller.EmailVerificationController;
import com.moadakku.user.controller.AccountRecoveryController;
import com.moadakku.user.enums.EmailVerificationError;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice(
    assignableTypes = {EmailVerificationController.class, AccountRecoveryController.class}
)
public class EmailVerificationExceptionHandler {

    // 같은 이메일로 인증번호 첫 발송이 동시에 들어오면 MySQL이 한쪽을 데드락으로 되돌린다(500).
    // 먼저 온 요청이 이미 보내는 중이므로 "잠시 후 다시 요청"(429, RESEND_TOO_SOON)으로 응답한다
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, String>> handleLockFailure(PessimisticLockingFailureException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .body(Map.of("code", EmailVerificationError.RESEND_TOO_SOON.name()));
    }

    @ExceptionHandler(EmailVerificationException.class)
    public ResponseEntity<Map<String, String>> handleEmailVerificationException(
        EmailVerificationException exception
    ) {

        EmailVerificationError error = exception.getError();

        HttpStatus status = switch (error) {

            case INVALID_PURPOSE,
                 PASSWORD_MISMATCH,
                 INVALID_VERIFICATION,
                 VERIFICATION_EXPIRED,
                 INVALID_CODE ->
                HttpStatus.BAD_REQUEST;

            case EMAIL_ALREADY_EXISTS,
                 ALREADY_VERIFIED,
                 ALREADY_USED ->
                HttpStatus.CONFLICT;

            case VERIFICATION_NOT_FOUND, ACCOUNT_NOT_FOUND ->
                HttpStatus.NOT_FOUND;

            case ATTEMPT_LIMIT_EXCEEDED,
                 RESEND_TOO_SOON ->
                HttpStatus.TOO_MANY_REQUESTS;

            case EMAIL_SEND_FAILED ->
                HttpStatus.SERVICE_UNAVAILABLE;
        };

        return ResponseEntity.status(status)
            .body(Map.of("code", error.name()));
    }
}
