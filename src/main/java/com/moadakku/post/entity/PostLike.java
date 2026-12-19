package com.moadakku.post.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity(name = "post_like")
public class PostLike extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "post_id")
    private Post post;

    public Integer getId() {
        return id;
    }

    public Post getPost() {
        return post;
    }
}
