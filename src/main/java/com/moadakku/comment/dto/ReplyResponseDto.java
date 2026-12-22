package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ReplyResponseDto {
    private final Integer replyId;
    private final Integer parentId;
    private final String content;

    public static ReplyResponseDto from(Comment comment) {
        return new ReplyResponseDto(
            comment.getId(),
            comment.getParent().getId(),
            comment.getContent()
        );
    }


}
