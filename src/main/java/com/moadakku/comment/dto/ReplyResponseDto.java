package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;
import lombok.AllArgsConstructor;
import lombok.Getter;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Getter
@AllArgsConstructor
public class ReplyResponseDto {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final Integer replyId;
    private final Integer parentId;
    private final CommentAuthorResponseDto author;
    private final String content;
    private final OffsetDateTime createdAt;

    public static ReplyResponseDto from(Comment comment) {
        return new ReplyResponseDto(
            comment.getId(),
            comment.getParent().getId(),
            CommentAuthorResponseDto.from(comment.getUser()),
            comment.getContent(),
            comment.getCreatedAt().atZone(SEOUL).toOffsetDateTime()
        );
    }
}
