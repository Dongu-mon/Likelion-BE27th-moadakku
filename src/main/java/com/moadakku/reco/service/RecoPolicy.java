package com.moadakku.reco.service;

import com.moadakku.reco.config.RecoProperties;
import com.moadakku.reco.entity.RecoType;
import com.moadakku.reco.repository.RecoSessionRepository;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.repository.SubscriptionRepository;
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
    private final SubscriptionRepository subscriptionRepository;
    private final RecoProperties properties;

    // 모꾸 플러스 이용 중인지: 구독 중, 해지 예약, 결제 유예는 기간 안이라 이용할 수 있다 (Subscription.canUsePlus)
    public boolean isPlusMember(Integer userId) {
        return subscriptionRepository.findByUser_Id(userId).map(Subscription::canUsePlus).orElse(false);
    }

    // 주간 잠자는 문구 추천(FUNC-SLEEP-004)은 플러스 회원 기능이다.
    // 개발 중에 구독 없이 시험하려면 moadakku.reco.weekly-plus-only=false 로 끌 수 있다
    public boolean canUseWeekly(Integer userId) {
        return !properties.weeklyPlusOnly() || isPlusMember(userId);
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

    // 플러스 회원이 무료 횟수를 넘겨 받는 조합 추천인지 (FUNC-SUB-026: 하루 2번째 이후 조합 추천은 유료 사용)
    // 새 세션을 저장하기 전에 부른다: 오늘 이미 받은 횟수가 무료 횟수 이상이면 이번 추천은 플러스 혜택으로 받는 것
    public boolean isPaidCombination(Integer userId) {
        if (!isPlusMember(userId)) {
            return false;
        }
        long used = sessionRepository.countByUserIdAndRecoTypeAndCreatedAtGreaterThanEqual(
            userId, RecoType.COMBINATION, LocalDate.now(KST).atStartOfDay());
        return used >= properties.freeDailyLimit();
    }

    // 횟수가 없으면 429
    public void assertWithinLimit(Integer userId) {
        Integer remaining = remainingCount(userId);
        if (remaining != null && remaining <= 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "오늘 무료 추천 횟수를 모두 사용했어요.");
        }
    }
}
