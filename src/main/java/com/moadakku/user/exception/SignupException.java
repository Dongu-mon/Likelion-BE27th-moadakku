package com.moadakku.user.exception;

import lombok.Getter;

@Getter
public class SignupException extends RuntimeException {

    private final Reason reason;

    public enum Reason {
        VALIDATION,
        CONFLICT
    }

    public SignupException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }
}