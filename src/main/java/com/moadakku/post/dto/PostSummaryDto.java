package com.moadakku.post.dto;

import com.moadakku.post.entity.Post;

import java.time.LocalDateTime;

public class PostSummaryDto {
    private Integer id;
    private String content;
    private String thumbnailUrl;
    private String thumbnailTheme;
    private String thumbnailColor;
    private LocalDateTime createdAt;

    public PostSummaryDto(Integer id, String content, String thumbnailUrl, String thumbnailTheme, String thumbnailColor, LocalDateTime createdAt) {
        this.id = id;
        this.content = content;
        this.thumbnailUrl = thumbnailUrl;
        this.thumbnailTheme = thumbnailTheme;
        this.thumbnailColor = thumbnailColor;
        this.createdAt = createdAt;
    }

    public static PostSummaryDto from(Post post, String thumbnailUrl, String thumbnailTheme, String thumbnailColor) {
        return new PostSummaryDto(
            post.getId(),
            post.getContent(),
            thumbnailUrl,
            thumbnailTheme,
            thumbnailColor,
            post.getCreatedAt()
        );
    }
}
