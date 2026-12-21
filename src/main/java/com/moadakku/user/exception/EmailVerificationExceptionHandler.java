package com.moadakku.user.exception;

import com.moadakku.user.controller.EmailVerificationController;
import com.moadakku.user.controller.AccountRecoveryController;
import com.moadakku.user.enums.EmailVerificationError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice(
    assignableTypes = {EmailVerificationController.class, AccountRecoveryController.class}
)
public class EmailVerificationExceptionHandler {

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
