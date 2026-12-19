package com.moadakku.post.entity;

import com.moadakku.post.enums.PostStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity(name = "Post")
public class Post {

    @Id @GeneratedValue
    @Column( name = "member_id")
    private Long id;

    private String content;
    @Embedded
    private PostStatus status;
    @OneToMany(mappedBy = "post")
    @Column(name = "post_like")
    private List<PostLike> postLikes = new ArrayList<>();
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;


    public Long getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public PostStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void update(String content, String tag) {

    }


}
