package com.moadakku.post.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.product.enums.ProductColorType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

// 작품 사진의 색상 태그. 대표 사진(sort_order 0)에만 저장한다
@Getter
@NoArgsConstructor
@Entity
@Table(name = "image_color")
public class ImageColor extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "post_image_id")
    private Integer postImageId;

    @Column(nullable = false, name = "color_id")
    private Integer colorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, name = "color_type")
    private ProductColorType colorType;

    @Column(nullable = false, precision = 4, scale = 3, name = "color_ratio")
    private BigDecimal colorRatio;

    @Column(nullable = false, name = "is_ai")
    private boolean isAi;

    public ImageColor(Integer postImageId, Integer colorId, ProductColorType colorType, BigDecimal colorRatio, boolean isAi) {
        this.postImageId = postImageId;
        this.colorId = colorId;
        this.colorType = colorType;
        this.colorRatio = colorRatio;
        this.isAi = isAi;
    }
}
