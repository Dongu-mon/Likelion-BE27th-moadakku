package com.moadakku.post.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 작품 사진의 테마 태그. 대표 사진(sort_order 0)에만 저장한다
@Getter
@NoArgsConstructor
@Entity
@Table(name = "image_theme")
public class ImageTheme extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "post_image_id")
    private Integer postImageId;

    @Column(nullable = false, name = "theme_id")
    private Integer themeId;

    @Column(nullable = false, name = "is_ai")
    private boolean isAi;

    public ImageTheme(Integer postImageId, Integer themeId, boolean isAi) {
        this.postImageId = postImageId;
        this.themeId = themeId;
        this.isAi = isAi;
    }
}
