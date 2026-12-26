package com.moadakku.reco.repository;

import com.moadakku.reco.entity.RecoSession;
import com.moadakku.reco.entity.RecoType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RecoSessionRepository extends JpaRepository<RecoSession, Integer> {

    // 내 추천 세션만 열 수 있다
    Optional<RecoSession> findByIdAndUserId(Integer id, Integer userId);

    // 주간 추천: 이번 주기(since 이후)에 이 기준 문구로 이미 만든 세션
    Optional<RecoSession> findFirstByUserIdAndRecoTypeAndBaseItemIdAndCreatedAtGreaterThanEqualOrderByIdDesc(
        Integer userId, RecoType recoType, Integer baseItemId, LocalDateTime since);
}
