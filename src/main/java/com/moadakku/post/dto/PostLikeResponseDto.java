package com.moadakku.post.dto;

public class PostLikeResponseDto {
    Long postId;
    boolean liked;
    int likeCount;

    public PostLikeResponseDto(Long postId, boolean liked, int likeCount) {
        this.postId = postId;
        this.liked = liked;
        this.likeCount = likeCount;
    }
}
