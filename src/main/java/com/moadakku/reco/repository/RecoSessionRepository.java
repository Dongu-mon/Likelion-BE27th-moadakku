package com.moadakku.reco.repository;

import com.moadakku.reco.entity.RecoSession;
import com.moadakku.reco.entity.RecoType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RecoSessionRepository extends JpaRepository<RecoSession, Integer> {

    // 내 추천 세션만 열 수 있다
    Optional<RecoSession> findByIdAndUserId(Integer id, Integer userId);

    // 주간 추천: 이번 주기(since 이후)에 이 기준 문구로 이미 만든 세션
    Optional<RecoSession> findFirstByUserIdAndRecoTypeAndBaseItemIdAndCreatedAtGreaterThanEqualOrderByIdDesc(
        Integer userId, RecoType recoType, Integer baseItemId, LocalDateTime since);

    // 오늘 가장 마지막으로 받은 추천 (화면을 다시 열었을 때 보여 주기)
    Optional<RecoSession> findFirstByUserIdAndRecoTypeAndCreatedAtGreaterThanEqualOrderByIdDesc(
        Integer userId, RecoType recoType, LocalDateTime since);

    // 가장 최근에 받은 추천 (사용 기록 화면에서 불러오기)
    Optional<RecoSession> findFirstByUserIdAndRecoTypeOrderByIdDesc(Integer userId, RecoType recoType);

    // 오늘 받은 추천 수 (무료 횟수 계산)
    long countByUserIdAndRecoTypeAndCreatedAtGreaterThanEqual(Integer userId, RecoType recoType, LocalDateTime since);

    // 한 주 동안 만든 세션 (지난 주 조회). from 이상 to 미만
    List<RecoSession> findAllByUserIdAndRecoTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByIdAsc(
        Integer userId, RecoType recoType, LocalDateTime from, LocalDateTime to);
}
