package com.moadakku.post.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity(name = "post_image")
public class PostImage {

    @Id
    @GeneratedValue
    @Column(name = "post_image_id")
    private Long id;

    @ManyToOne
    @JoinColumn(name = "post_id")
    private Post post;

    @Column(name = "image_url")
    private String imageUrl;
    @Column(name = "sort_order")
    private int sortOrder;
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    protected PostImage() {
    }

    public PostImage(Post post,  String imageUrl, int sortOrder) {
        this.post = post;
        this.sortOrder = sortOrder;
        this.imageUrl = imageUrl;
    }

    public Long getId() {
        return id;
    }

    public Post getPost() {
        return post;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
