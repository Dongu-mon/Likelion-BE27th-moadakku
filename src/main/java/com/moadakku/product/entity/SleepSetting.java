package com.moadakku.product.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;

// 잠자는 문구 추천 설정. 회원마다 한 줄이고, 저장한 적이 없으면 기본값(30일, 일요일)을 쓴다
@Getter
@NoArgsConstructor
@Entity
@Table(name = "sleep_setting")
public class SleepSetting extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, name = "user_id")
    private Integer userId;

    @Column(nullable = false, name = "inactive_days")
    private Integer inactiveDays = 30;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, name = "reco_weekday", length = 10)
    private DayOfWeek recoWeekday = DayOfWeek.SUNDAY;

    public SleepSetting(Integer userId) {
        this.userId = userId;
    }

    public void update(Integer inactiveDays, DayOfWeek recoWeekday) {
        this.inactiveDays = inactiveDays;
        this.recoWeekday = recoWeekday;
    }
}
