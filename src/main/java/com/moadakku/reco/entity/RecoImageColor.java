package com.moadakku.reco.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

// 작품 사진의 색상 태그(image_color). 참고 작품 추천에서 읽기만 한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "RecoImageColor")
@Table(name = "image_color")
public class RecoImageColor {

    @Id
    private Integer id;

    @Column(name = "post_image_id", nullable = false)
    private Integer postImageId;

    @Column(name = "color_id", nullable = false)
    private Integer colorId;

    @Column(name = "color_ratio", nullable = false)
    private BigDecimal colorRatio;
}
