package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
public class ReplyResponseDto {
    private final Integer replyId;
    private final Integer parentId;
    private final CommentAuthorResponseDto author;
    private final String content;
    private final LocalDateTime createdAt;

    public static ReplyResponseDto from(Comment comment, CommentAuthorResponseDto author) {
        return new ReplyResponseDto(
            comment.getId(),
            comment.getParent().getId(),
            author,
            comment.getContent(),
            comment.getCreatedAt()
        );
    }


}
