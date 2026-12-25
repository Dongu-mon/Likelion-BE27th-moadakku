package com.moadakku.product.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 사용 기록 한 건에 들어간 문구 하나
@Getter
@NoArgsConstructor
@Entity
@Table(name = "usage_record_product")
public class UsageRecordProduct extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "usage_record_id")
    private Integer usageRecordId;

    @Column(nullable = false, name = "user_product_id")
    private Integer userProductId;

    public UsageRecordProduct(Integer usageRecordId, Integer userProductId) {
        this.usageRecordId = usageRecordId;
        this.userProductId = userProductId;
    }
}
