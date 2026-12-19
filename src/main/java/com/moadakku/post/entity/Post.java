package com.moadakku.post.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.post.enums.PostStatus;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity(name = "Post")
public class Post extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String content;

    @Enumerated(EnumType.STRING)
    private PostStatus status;

    @OneToMany(mappedBy = "post")
    private List<PostLike> postLikes = new ArrayList<>();

    public Integer getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public PostStatus getStatus() {
        return status;
    }

    public void update(String content, String tag) {
    }
}
