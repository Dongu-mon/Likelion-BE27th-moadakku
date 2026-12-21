package com.moadakku.user.exception;

import com.moadakku.user.controller.UserController;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.sql.SQLException;

@ControllerAdvice(assignableTypes = UserController.class)
public class SignupExceptionHandler {

    @ExceptionHandler(SignupException.class)
    public ResponseEntity<Void> handleSignupException(
            SignupException exception) {

        HttpStatus status = switch (exception.getReason()) {
            case VALIDATION -> HttpStatus.BAD_REQUEST;
            case CONFLICT -> HttpStatus.CONFLICT;
        };

        return ResponseEntity.status(status).build();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Void> handleValidationException(
            MethodArgumentNotValidException exception) {

        return ResponseEntity.badRequest().build();
    }

    // 동시 회원가입으로 인한 DB 중복 충돌 처리
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Void> handleDataIntegrityViolation(
            DataIntegrityViolationException exception) {

        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof SQLException sqlException
                    && sqlException.getErrorCode() == 1062) {

                String message = sqlException.getMessage();

                if (message != null
                        && (message.contains("uk_user_login_id")
                        || message.contains("uk_user_email")
                        || message.contains("uk_user_nickname"))) {

                    return ResponseEntity.status(
                        HttpStatus.CONFLICT
                    ).build();
                }
            }

            cause = cause.getCause();
        }

        return ResponseEntity.internalServerError().build();
    }
}