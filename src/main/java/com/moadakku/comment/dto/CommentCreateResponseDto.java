package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Getter
@AllArgsConstructor
public class CommentCreateResponseDto {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final Integer commentId;
    private final String content;
    private final OffsetDateTime createdAt;

    public static CommentCreateResponseDto from(Comment comment) {
        return new CommentCreateResponseDto(
            comment.getId(),
            comment.getContent(),
            comment.getCreatedAt().atZone(SEOUL).toOffsetDateTime()
        );
    }
}
