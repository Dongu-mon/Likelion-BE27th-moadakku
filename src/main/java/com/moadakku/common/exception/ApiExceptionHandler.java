package com.moadakku.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

// JSON API(@RestController) 공통 예외 처리: 코드에 적은 한국어 이유를 {"message": "..."}로 돌려준다.
// 화면(@Controller)은 여기서 처리하지 않고 오류 화면으로 간다.
// 순서를 가장 뒤로 둬서, 컨트롤러 안의 @ExceptionHandler와 기능별 핸들러(이메일 인증, 회원가입 등)가 먼저 처리한다.
@Slf4j
@Order(Ordered.LOWEST_PRECEDENCE)
@RestControllerAdvice(annotations = RestController.class)
public class ApiExceptionHandler {

    // 서비스에서 던진 ResponseStatusException: 상태 코드와 이유를 그대로 전달
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleStatus(ResponseStatusException e) {
        if (e.getStatusCode().is5xxServerError()) {
            log.error("요청 처리 중 서버 오류", e);
        }
        return message(e.getStatusCode().value(), e.getReason() != null ? e.getReason() : "요청을 처리하지 못했어요.");
    }

    // @Valid 요청 본문 검증 실패: 첫 번째 오류 문구
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException e) {
        String reason = e.getBindingResult().getFieldErrors().stream()
            .findFirst().map(FieldError::getDefaultMessage).orElse("입력한 내용을 다시 확인해 주세요.");
        return message(400, reason);
    }

    // 메서드 파라미터 검증 실패 (@Min, @Size 등을 파라미터에 직접 붙인 경우)
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, String>> handleMethodValidation(HandlerMethodValidationException e) {
        String reason = e.getAllErrors().stream()
            .findFirst().map(error -> error.getDefaultMessage()).orElse("입력한 내용을 다시 확인해 주세요.");
        return message(400, reason);
    }

    // ?status=ABC, /api/posts/abc처럼 형식이 맞지 않는 값
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return message(400, "요청 값이 올바르지 않아요: " + e.getName());
    }

    // 필수 파라미터 누락
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, String>> handleMissingParam(MissingServletRequestParameterException e) {
        return message(400, "필요한 값이 빠졌어요: " + e.getParameterName());
    }

    // 파일 없이 보낸 업로드 요청 (파일 파라미터가 없거나, multipart 요청이 아님)
    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<Map<String, String>> handleMissingFile(Exception e) {
        if (e instanceof MaxUploadSizeExceededException) {
            return message(413, "사진은 한 장에 10MB까지 올릴 수 있어요.");
        }
        return message(400, "사진 파일을 함께 보내 주세요.");
    }

    // JSON 형식이 틀렸거나 enum에 없는 값
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleNotReadable(HttpMessageNotReadableException e) {
        return message(400, "요청 형식이 올바르지 않아요.");
    }

    private ResponseEntity<Map<String, String>> message(int status, String reason) {
        return ResponseEntity.status(status).body(Map.of("message", reason));
    }
}
