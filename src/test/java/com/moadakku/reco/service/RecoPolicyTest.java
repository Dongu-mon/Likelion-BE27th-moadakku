package com.moadakku.reco.service;

import com.moadakku.reco.config.RecoProperties;
import com.moadakku.reco.entity.RecoType;
import com.moadakku.reco.repository.RecoSessionRepository;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.repository.SubscriptionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecoPolicyTest {

    private static final Integer USER_ID = 1;

    @Mock
    private RecoSessionRepository sessionRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;

    private RecoPolicy policy(boolean limitEnabled, int freeDailyLimit, boolean weeklyPlusOnly) {
        RecoProperties properties = new RecoProperties(
            10, 0.5, 0.3, 0.2, 0.1, 7, limitEnabled, freeDailyLimit, weeklyPlusOnly, true, true);
        return new RecoPolicy(sessionRepository, subscriptionRepository, properties);
    }

    private void subscription(boolean canUsePlus) {
        Subscription subscription = mock(Subscription.class);
        when(subscription.canUsePlus()).thenReturn(canUsePlus);
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(subscription));
    }

    private void usedToday(long count) {
        when(sessionRepository.countByUserIdAndRecoTypeAndCreatedAtGreaterThanEqual(
            eq(USER_ID), eq(RecoType.COMBINATION), any(LocalDateTime.class))).thenReturn(count);
    }

    @Test
    @DisplayName("이용 가능한 구독이면 플러스 회원")
    void plusWhenSubscriptionUsable() {
        subscription(true);

        assertTrue(policy(true, 1, true).isPlusMember(USER_ID));
    }

    @Test
    @DisplayName("만료·해지된 구독이면 플러스가 아니다")
    void notPlusWhenSubscriptionExpired() {
        subscription(false);

        assertFalse(policy(true, 1, true).isPlusMember(USER_ID));
    }

    @Test
    @DisplayName("구독 기록이 없으면 플러스가 아니다")
    void notPlusWithoutSubscription() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());

        assertFalse(policy(true, 1, true).isPlusMember(USER_ID));
    }

    @Test
    @DisplayName("무료 회원: 오늘 0번 썼으면 1번 남음")
    void freeUserHasOneLeft() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        usedToday(0);

        assertEquals(1, policy(true, 1, true).remainingCount(USER_ID));
    }

    @Test
    @DisplayName("무료 회원: 이미 1번 썼으면 0번 남음")
    void freeUserHasNoneLeft() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        usedToday(1);

        assertEquals(0, policy(true, 1, true).remainingCount(USER_ID));
    }

    @Test
    @DisplayName("사용 횟수가 한도를 넘어도 남은 횟수는 음수가 되지 않는다")
    void remainingNeverNegative() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        usedToday(5);

        assertEquals(0, policy(true, 1, true).remainingCount(USER_ID));
    }

    @Test
    @DisplayName("플러스 회원은 무제한(null)")
    void plusIsUnlimited() {
        subscription(true);

        assertNull(policy(true, 1, true).remainingCount(USER_ID));
    }

    @Test
    @DisplayName("제한 기능을 끄면 무료 회원도 무제한(null)")
    void limitDisabledIsUnlimited() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());

        assertNull(policy(false, 1, true).remainingCount(USER_ID));
    }

    @Test
    @DisplayName("무료 한도가 3이면 2번 썼을 때 1번 남음")
    void customFreeLimit() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        usedToday(2);

        assertEquals(1, policy(true, 3, true).remainingCount(USER_ID));
    }

    @Test
    @DisplayName("횟수를 다 쓰면 429")
    void assertWithinLimitThrows429() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        usedToday(1);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
            () -> policy(true, 1, true).assertWithinLimit(USER_ID));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatusCode());
    }

    @Test
    @DisplayName("횟수가 남았으면 통과")
    void assertWithinLimitPasses() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        usedToday(0);

        assertDoesNotThrow(() -> policy(true, 1, true).assertWithinLimit(USER_ID));
    }

    @Test
    @DisplayName("플러스 회원은 횟수와 상관없이 통과")
    void plusAlwaysPasses() {
        subscription(true);
        usedToday(10);

        assertDoesNotThrow(() -> policy(true, 1, true).assertWithinLimit(USER_ID));
    }

    @Test
    @DisplayName("주간 추천: 플러스 전용이면 무료 회원은 못 쓴다")
    void weeklyPlusOnlyBlocksFree() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());

        assertFalse(policy(true, 1, true).canUseWeekly(USER_ID));
    }

    @Test
    @DisplayName("주간 추천: 플러스 전용 설정을 끄면 무료 회원도 쓴다")
    void weeklyPlusOnlyOffAllowsFree() {
        when(subscriptionRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());

        assertTrue(policy(true, 1, false).canUseWeekly(USER_ID));
    }

    @Test
    @DisplayName("주간 추천: 플러스 회원은 쓴다")
    void weeklyAllowsPlus() {
        subscription(true);

        assertTrue(policy(true, 1, true).canUseWeekly(USER_ID));
    }
}
