package com.moadakku.comment.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CommentAuthorResponseDto {
    private final Integer memberId;
    private final String nickname;
}
