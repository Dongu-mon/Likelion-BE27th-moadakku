package com.moadakku.post.dto;

import com.moadakku.post.entity.Post;

import java.time.LocalDateTime;

public class PostSummaryDto {
    private Integer id;
    private String content;
    private String thumbnailUrl;
    private LocalDateTime createdAt;

    public PostSummaryDto(Integer id, String content, String thumbnailUrl, LocalDateTime createdAt) {
        this.id = id;
        this.content = content;
        this.thumbnailUrl = thumbnailUrl;
        this.createdAt = createdAt;
    }

    public static PostSummaryDto from(Post post, String thumbnailUrl) {
        return new PostSummaryDto(
            post.getId(),
            post.getContent(),
            thumbnailUrl,
            post.getCreatedAt()
        );
    }
}
