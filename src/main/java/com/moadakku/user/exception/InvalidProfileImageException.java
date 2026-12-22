package com.moadakku.user.exception;

public class InvalidProfileImageException extends RuntimeException {

    public InvalidProfileImageException() {
        super("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.");
    }
}
