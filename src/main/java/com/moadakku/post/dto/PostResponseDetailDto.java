package com.moadakku.post.dto;

import java.util.List;

public class PostResponseDetailDto {

    private String content;
    private List<PostImageResponseDto> images;
    private int likeCount;
    private boolean liked;

    public PostResponseDetailDto(
        String content,
        List<PostImageResponseDto> images,
        int likeCount,
        boolean liked
    ) {
        this.content = content;
        this.images = images;
        this.likeCount = likeCount;
        this.liked = liked;
    }

    public PostResponseDetailDto(String content, List<PostImageResponseDto> images, int likeCount) {
        this(content, images, likeCount, false);
    }

    public String getContent() {
        return content;
    }

    public List<PostImageResponseDto> getImages() {
        return images;
    }

    public int getLikeCount() {
        return likeCount;
    }

    public boolean isLiked() {
        return liked;
    }

    public record PostImageResponseDto(
        Integer id,
        String imageUrl,
        int sortOrder,
        String theme,
        String color
    ) {
    }
}
