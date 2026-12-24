package com.moadakku.product.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.product.enums.ProductColorType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
@Entity
@Table(name = "product_color")
public class ProductColor extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "product_id")
    private Integer productId;

    @Column(nullable = false, name = "color_id")
    private Integer colorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, name = "color_type")
    private ProductColorType productColorType =  ProductColorType.MAIN;

    @Column(nullable = false, precision = 4, scale = 3, name = "color_ratio")
    private BigDecimal colorRatio;

    @Column(nullable = false)
    private boolean isAi = false;

    public ProductColor(Integer productId, Integer colorId, ProductColorType productColorType, BigDecimal colorRatio, boolean isAi) {
        this.productId = productId;
        this.colorId = colorId;
        this.productColorType = productColorType;
        this.colorRatio = colorRatio;
        this.isAi = isAi;
    }
}
