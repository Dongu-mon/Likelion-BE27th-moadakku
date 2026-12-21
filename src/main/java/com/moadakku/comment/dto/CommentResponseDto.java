package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
public class CommentResponseDto {
    private final Integer commentId;
    private final CommentAuthorResponseDto author;
    private final String content;
    private final LocalDateTime createdAt;
    private final long replyCount;

    public static CommentResponseDto from(Comment comment, CommentAuthorResponseDto author, long replyCount) {
        return new CommentResponseDto(
            comment.getId(),
            author,
            comment.getContent(),
            comment.getCreatedAt(),
            replyCount

        );
    }


}
