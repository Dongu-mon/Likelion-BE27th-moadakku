package com.moadakku.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class CommentUpdateRequestDto {
    @NotBlank(message = "댓글 내용을 입력해주세요.")
    @Size(max = 300, message = "댓글은 300자 이하로 작성해주세요.")
    private String content;
}
