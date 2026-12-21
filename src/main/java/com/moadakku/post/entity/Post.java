package com.moadakku.post.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.post.enums.PostStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Getter
@NoArgsConstructor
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

    public void update(String content) {
        this.content = content;
    }

    public Post(String content, PostStatus status) {
        this.content = content;
        this.status = status;
    }
}
