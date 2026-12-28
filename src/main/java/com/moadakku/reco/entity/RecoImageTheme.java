package com.moadakku.reco.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 작품 사진의 테마 태그(image_theme). 참고 작품 추천에서 읽기만 한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "RecoImageTheme")
@Table(name = "image_theme")
public class RecoImageTheme {

    @Id
    private Integer id;

    @Column(name = "post_image_id", nullable = false)
    private Integer postImageId;

    @Column(name = "theme_id", nullable = false)
    private Integer themeId;
}
