package com.moadakku.reco.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 조합에 들어간 추천 문구 (기준 문구는 세션에 있고 여기에는 추천된 문구만 넣는다)
@Getter
@NoArgsConstructor
@Entity
@Table(name = "reco_combination_product",
    uniqueConstraints = @UniqueConstraint(columnNames = {"reco_combination_id", "user_product_id"}))
public class RecoCombinationProduct extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "reco_combination_id")
    private Integer recoCombinationId;

    @Column(nullable = false, name = "user_product_id")
    private Integer userProductId;

    public RecoCombinationProduct(Integer recoCombinationId, Integer userProductId) {
        this.recoCombinationId = recoCombinationId;
        this.userProductId = userProductId;
    }
}
