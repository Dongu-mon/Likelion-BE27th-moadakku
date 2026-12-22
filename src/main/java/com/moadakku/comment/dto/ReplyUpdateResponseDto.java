package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;

public record ReplyUpdateResponseDto(Integer replyId, String content) {
    public static ReplyUpdateResponseDto from(Comment reply) {
        return new ReplyUpdateResponseDto(reply.getId(), reply.getContent());
    }
}
