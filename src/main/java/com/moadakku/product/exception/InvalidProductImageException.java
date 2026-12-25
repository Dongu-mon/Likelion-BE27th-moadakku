package com.moadakku.product.exception;

public class InvalidProductImageException extends RuntimeException {

    public InvalidProductImageException() {
        super("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.");
    }
}
