package com.moadakku.reco.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

// 추천 세션이 만든 조합. 점수는 내부 기록용이라 화면과 응답에는 내보내지 않는다
@Getter
@NoArgsConstructor
@Entity
@Table(name = "reco_combination")
public class RecoCombination extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "reco_session_id")
    private Integer recoSessionId;

    @Column(nullable = false, name = "internal_score", precision = 5, scale = 4)
    private BigDecimal internalScore;

    public RecoCombination(Integer recoSessionId, BigDecimal internalScore) {
        this.recoSessionId = recoSessionId;
        this.internalScore = internalScore;
    }
}
