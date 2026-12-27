package com.moadakku.reco.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 조합 추천 한 번. 누가 어떤 기준 문구로 언제 받았는지 남긴다 (생성 일시는 BaseEntity)
@Getter
@NoArgsConstructor
@Entity
@Table(name = "reco_session", indexes = @Index(name = "idx_reco_session_user_type_created", columnList = "user_id, reco_type, created_at"))
public class RecoSession extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "user_id")
    private Integer userId;

    // 기준 문구 (user_product.id)
    @Column(nullable = false, name = "user_product_id")
    private Integer baseItemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, name = "reco_type", length = 20)
    private RecoType recoType;

    // 유료 기능으로 받았는지 (구독 기능이 생기면 사용)
    @Column(nullable = false, name = "is_paid_feature_used")
    private boolean isPaidFeatureUsed = false;

    // 주간 추천처럼 유료 기능으로 만든 세션 표시
    public void markPaidFeatureUsed() {
        this.isPaidFeatureUsed = true;
    }

    public RecoSession(Integer userId, Integer baseItemId, RecoType recoType) {
        this.userId = userId;
        this.baseItemId = baseItemId;
        this.recoType = recoType;
    }
}
