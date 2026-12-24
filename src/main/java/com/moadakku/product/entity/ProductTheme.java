package com.moadakku.product.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@Entity
@Table(name = "product_theme")
public class ProductTheme extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "product_id")
    private Integer productId;

    @Column(nullable = false, name = "theme_id")
    private Integer themeId;

    @Column(nullable = false, name = "is_ai")
    private boolean isAi = false;

    public ProductTheme(Integer productId, Integer themeId, boolean isAi) {
        this.productId = productId;
        this.themeId = themeId;
        this.isAi = isAi;
    }
}
