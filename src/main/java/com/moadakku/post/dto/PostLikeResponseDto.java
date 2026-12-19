package com.moadakku.post.dto;

public class PostLikeResponseDto {

    Integer postId;
    boolean liked;
    int likeCount;

    public PostLikeResponseDto(Integer postId, boolean liked, int likeCount) {
        this.postId = postId;
        this.liked = liked;
        this.likeCount = likeCount;
    }
}
