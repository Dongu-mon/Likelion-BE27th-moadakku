package com.moadakku.product.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

// 문구 사용 기록 한 건. 어떤 문구를 썼는지는 UsageRecordProduct에 저장한다
@Getter
@NoArgsConstructor
@Entity
@Table(name = "usage_record")
public class UsageRecord extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "used_date")
    private LocalDate usedDate;

    @Column(nullable = false, name = "user_id")
    private Integer userId;

    // 추천 조합으로 만든 기록이면 조합 ID, 직접 고른 기록이면 null
    @Column(name = "reco_combination_id")
    private Integer recoCombinationId;

    public UsageRecord(Integer userId, LocalDate usedDate) {
        this.userId = userId;
        this.usedDate = usedDate;
    }

    // 추천 조합으로 만든 기록
    public UsageRecord(Integer userId, LocalDate usedDate, Integer recoCombinationId) {
        this(userId, usedDate);
        this.recoCombinationId = recoCombinationId;
    }
}
