package com.moadakku.post.dto;

import com.moadakku.post.entity.PostImage;

import java.util.List;

public class PostResponseDetailDto {
    private String content;
    private List<String> imageUrl;
    private int likeCount;
    private boolean liked;

    public PostResponseDetailDto(String content, List<String> imageUrl, int likeCount, boolean liked) {
        this.content = content;
        this.imageUrl = imageUrl;
        this.likeCount = likeCount;
        this.liked = liked;
    }

    public PostResponseDetailDto(String content, List<String> imageUrl, int likeCount) {
        this.content = content;
        this.imageUrl = imageUrl;
        this.likeCount = likeCount;
    }
}
