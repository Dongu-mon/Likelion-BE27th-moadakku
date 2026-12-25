package com.moadakku.product.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.ProductSource;
import com.moadakku.product.enums.ProductStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@Entity
@Table(name = "product")
public class Product extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductCategory category;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "image_url", length = 255)
    private String imageUrl;

    @Column(name = "artist_name", length = 30)
    private String artistName; // 직접 등록할 때 비워 두면 null

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ProductSource source;

    @Column(name = "source_item_id", length = 40)
    private String sourceItemId; // 문구 원본 코드

    @Column(name = "register_id")
    private Integer registerId; // 등록한 유저 아이디, 크롤링 데이터이면 null

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status = ProductStatus.ACTIVE;

    public Product(ProductCategory category, String name, String imageUrl, String artistName, ProductSource source, String sourceItemId, Integer registerId) {
        this.category = category;
        this.name = name;
        this.imageUrl = imageUrl;
        this.artistName = artistName;
        this.source = source;
        this.sourceItemId = sourceItemId;
        this.registerId = registerId;
    }

    // 다른 회원에게도 보이는 문구인지 확인. 숨긴 문구와 회원이 직접 등록한 문구는 제외한다
    public boolean isSearchable() {
        return status == ProductStatus.ACTIVE && source != ProductSource.USER;
    }
}
