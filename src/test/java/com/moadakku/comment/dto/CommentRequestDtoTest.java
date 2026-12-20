package com.moadakku.comment.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommentRequestDtoTest {
    // mapper는 요청 JSON을 DTO로 바꾸고, validator는 @NotBlank와 @Size를 검사한다.
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final Validator validator = FACTORY.getValidator();

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @Test
    void 한_글자도_댓글로_쓸_수_있다() {
        checkValidContent("가");
    }

    @Test
    void 댓글은_300자까지_쓸_수_있다() {
        checkValidContent("가".repeat(300));
    }

    @Test
    void 내용이_누락되면_거부한다() {
        checkError("{}", "댓글 내용을 입력해주세요.");
    }

    @Test
    void 내용이_null이면_거부한다() {
        checkError("{\"content\":null}", "댓글 내용을 입력해주세요.");
    }

    @Test
    void 빈_문자열은_거부한다() {
        checkError("{\"content\":\"\"}", "댓글 내용을 입력해주세요.");
    }

    @Test
    void 공백만_있으면_거부한다() {
        checkError("{\"content\":\"   \"}", "댓글 내용을 입력해주세요.");
    }

    @Test
    void 댓글이_301자면_거부한다() {
        String content = "가".repeat(301);
        String json = mapper.writeValueAsString(Map.of("content", content));

        checkError(json, "댓글은 300자 이하로 작성해주세요.");
    }

    // 작성과 수정의 입력 규칙이 같아서 같은 내용으로 둘 다 확인한다.
    private void checkValidContent(String content) {
        // 준비
        String json = mapper.writeValueAsString(Map.of("content", content));

        // 실행
        CommentCreateRequestDto create = mapper.readValue(json, CommentCreateRequestDto.class);
        CommentUpdateRequestDto update = mapper.readValue(json, CommentUpdateRequestDto.class);

        // 확인
        assertEquals(content, create.getContent());
        assertEquals(content, update.getContent());
        assertTrue(validator.validate(create).isEmpty());
        assertTrue(validator.validate(update).isEmpty());
    }

    private void checkError(String json, String expectedMessage) {
        // 준비
        CommentCreateRequestDto create = mapper.readValue(json, CommentCreateRequestDto.class);
        CommentUpdateRequestDto update = mapper.readValue(json, CommentUpdateRequestDto.class);

        checkContentError(create, expectedMessage);
        checkContentError(update, expectedMessage);
    }

    private void checkContentError(Object request, String expectedMessage) {
        // 실행
        var errors = validator.validate(request);

        // 확인: content에 기대한 오류가 한 개만 나와야 한다.
        assertEquals(1, errors.size());
        for (var error : errors) {
            assertEquals("content", error.getPropertyPath().toString());
            assertEquals(expectedMessage, error.getMessage());
        }
    }
}
