package com.moadakku.user.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SignupExceptionHandlerTest {

    private final SignupExceptionHandler handler =
        new SignupExceptionHandler();

    @Test
    void duplicateLoginIdReturns409() {
        assertDuplicateConflict("uk_user_login_id");
    }

    @Test
    void duplicateEmailReturns409() {
        assertDuplicateConflict("uk_user_email");
    }

    @Test
    void duplicateNicknameReturns409() {
        assertDuplicateConflict("uk_user_nickname");
    }

    @Test
    void unknownDuplicateKeyReturns500() {
        SQLException cause = new SQLException(
            "Duplicate entry for key 'unknown_key'",
            "23000",
            1062
        );

        DataIntegrityViolationException exception =
            new DataIntegrityViolationException("DB error", cause);

        assertEquals(
            HttpStatus.INTERNAL_SERVER_ERROR,
            handler.handleDataIntegrityViolation(exception)
                .getStatusCode()
        );
    }

    @Test
    void checkConstraintViolationReturns500() {
        SQLException cause = new SQLException(
            "Check constraint 'ck_user_nickname' is violated",
            "HY000",
            3819
        );

        DataIntegrityViolationException exception =
            new DataIntegrityViolationException("DB error", cause);

        assertEquals(
            HttpStatus.INTERNAL_SERVER_ERROR,
            handler.handleDataIntegrityViolation(exception)
                .getStatusCode()
        );
    }

    @Test
    void exceptionWithoutSqlCauseReturns500() {
        DataIntegrityViolationException exception =
            new DataIntegrityViolationException("DB error");

        assertEquals(
            HttpStatus.INTERNAL_SERVER_ERROR,
            handler.handleDataIntegrityViolation(exception)
                .getStatusCode()
        );
    }

    private void assertDuplicateConflict(String constraintName) {
        SQLException cause = new SQLException(
            "Duplicate entry for key 'user." + constraintName + "'",
            "23000",
            1062
        );

        DataIntegrityViolationException exception =
            new DataIntegrityViolationException(
                "DB error",
                new RuntimeException(cause)
            );

        assertEquals(
            HttpStatus.CONFLICT,
            handler.handleDataIntegrityViolation(exception)
                .getStatusCode()
        );
    }
}