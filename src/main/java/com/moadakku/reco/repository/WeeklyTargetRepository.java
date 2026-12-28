package com.moadakku.reco.repository;

import com.moadakku.product.entity.SleepSetting;
import com.moadakku.user.enums.UserStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.util.List;

// 주간 추천 대상 회원 찾기 (FUNC-SLEEP-005)
public interface WeeklyTargetRepository extends Repository<SleepSetting, Integer> {

    // 설정을 저장한 회원 중 추천 요일이 day인 활동 회원
    @Query("""
        SELECT s.userId FROM SleepSetting s
        WHERE s.recoWeekday = :day
          AND EXISTS (SELECT 1 FROM User u WHERE u.id = s.userId AND u.status = :status)
        """)
    List<Integer> findUserIdsByWeekday(@Param("day") DayOfWeek day, @Param("status") UserStatus status);

    // 설정을 저장한 적이 없는 활동 회원 (기본 요일을 쓴다)
    @Query("""
        SELECT u.id FROM User u
        WHERE u.status = :status
          AND NOT EXISTS (SELECT 1 FROM SleepSetting s WHERE s.userId = u.id)
        """)
    List<Integer> findUserIdsWithoutSetting(@Param("status") UserStatus status);
}
