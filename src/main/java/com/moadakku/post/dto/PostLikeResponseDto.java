package com.moadakku.post.dto;

public class PostLikeResponseDto {

    private final Integer postId;
    private final boolean liked;
    private final int likeCount;

    public PostLikeResponseDto(Integer postId, boolean liked, int likeCount) {
        this.postId = postId;
        this.liked = liked;
        this.likeCount = likeCount;
    }

    public Integer getPostId() {
        return postId;
    }

    public boolean isLiked() {
        return liked;
    }

    public int getLikeCount() {
        return likeCount;
    }
}
