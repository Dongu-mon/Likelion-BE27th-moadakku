package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;

public record CommentUpdateResponseDto(Integer commentId, String content) {
    public static CommentUpdateResponseDto from(Comment comment) {
        return new CommentUpdateResponseDto(comment.getId(), comment.getContent());
    }
}
