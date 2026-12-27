package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Getter
@AllArgsConstructor
public class CommentResponseDto {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final Integer commentId;
    private final CommentAuthorResponseDto author;
    private final String content;
    private final OffsetDateTime createdAt;
    private final long replyCount;
    private final CommentStatus status;              // ACTIVE / DELETED / HIDDEN

    public static CommentResponseDto from(Comment comment, CommentAuthorResponseDto author, long replyCount) {
        boolean visible = comment.getStatus() == CommentStatus.ACTIVE;
        return new CommentResponseDto(
            comment.getId(),
            visible ? author : null,
            visible ? comment.getContent() : null,
            comment.getCreatedAt().atZone(SEOUL).toOffsetDateTime(),
            replyCount,
            comment.getStatus()
        );
    }

}
