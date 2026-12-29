package com.moadakku.common.exception;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

// 업로드 용량 초과(413)에 안내 문구를 담는다.
// 이 오류는 어느 컨트롤러가 받을지 정하기 전에 나서, 범위를 정하지 않은 핸들러만 잡을 수 있다.
// 사진 업로드는 모두 화면의 JS(fetch)로 보내므로 JSON {"message": "..."}로 돌려준다.
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class UploadLimitExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(413)
            .body(Map.of("message", "사진은 한 장에 10MB, 한 번에 모두 합쳐 100MB까지 올릴 수 있어요."));
    }
}
