package com.moadakku.reco.service;

import com.moadakku.reco.config.RecoProperties;
import com.moadakku.reco.entity.RecoType;
import com.moadakku.reco.repository.RecoSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;

// 조합 추천 횟수 제한: 무료 회원은 한국 시간 기준 하루 1회, 플러스 회원은 제한 없음
// 횟수는 오늘 저장된 일반 조합 추천(COMBINATION) 세션 수로 센다. 별도 횟수 테이블이 없다
// 추천이 실패하거나 결과가 없으면 세션이 저장되지 않으므로 횟수가 줄지 않는다 (차감 복구와 같은 효과)
// 주간 활용 조합(SLEEP)은 횟수에 넣지 않는다
@Component
@RequiredArgsConstructor
public class RecoPolicy {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final RecoSessionRepository sessionRepository;
    private final RecoProperties properties;

    // 임시: 구독 기능이 없어서 모든 회원을 무료로 본다. 구독 코드가 생기면 이 메서드만 바꾸면 된다
    public boolean isPlusMember(Integer userId) {
        return false;
    }

    // 오늘 남은 무료 횟수. 플러스 회원이거나 제한을 껐으면 null(무제한)
    public Integer remainingCount(Integer userId) {
        if (!properties.limitEnabled() || isPlusMember(userId)) {
            return null;
        }
        long used = sessionRepository.countByUserIdAndRecoTypeAndCreatedAtGreaterThanEqual(
            userId, RecoType.COMBINATION, LocalDate.now(KST).atStartOfDay());
        return (int) Math.max(0, properties.freeDailyLimit() - used);
    }

    // 횟수가 없으면 429
    public void assertWithinLimit(Integer userId) {
        Integer remaining = remainingCount(userId);
        if (remaining != null && remaining <= 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "오늘 무료 추천 횟수를 모두 사용했어요.");
        }
    }
}
