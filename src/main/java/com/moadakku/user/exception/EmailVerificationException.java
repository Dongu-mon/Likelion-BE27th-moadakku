package com.moadakku.user.exception;

import com.moadakku.user.enums.EmailVerificationError;

public class EmailVerificationException extends RuntimeException {

    private final EmailVerificationError error;

    public EmailVerificationException(EmailVerificationError error) {
        super(error.name());
        this.error = error;
    }

    public EmailVerificationException(
        EmailVerificationError error, Throwable cause) {
        super(error.name(), cause);
        this.error = error;
    }

    public EmailVerificationError getError() {
        return error;
    }
}
