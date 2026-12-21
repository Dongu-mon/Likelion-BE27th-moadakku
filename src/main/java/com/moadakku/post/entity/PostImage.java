package com.moadakku.post.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@Entity(name = "post_image")
public class PostImage extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "post_id")
    private Post post;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "sort_order")
    private int sortOrder;

//    private String theme;
//    private String color;

    public PostImage(Post post, String imageUrl, int sortOrder) {
        this.post = post;
        this.sortOrder = sortOrder;
        this.imageUrl = imageUrl;
    }

//    public PostImage( Post post, String imageUrl, int sortOrder, String theme, String color) {
//        this.post = post;
//        this.imageUrl = imageUrl;
//        this.sortOrder = sortOrder;
//        this.theme = theme;
//        this.color = color;
//    }

//    public void update(String theme, String color) {
//        this.theme = theme;
//        this.color = color;
//    }
}
