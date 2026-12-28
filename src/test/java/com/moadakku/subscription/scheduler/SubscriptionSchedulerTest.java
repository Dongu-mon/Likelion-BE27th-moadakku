package com.moadakku.subscription.scheduler;

import com.moadakku.common.enums.SchedulerJobName;
import com.moadakku.common.service.SchedulerLogService;
import com.moadakku.subscription.service.SubscriptionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SubscriptionSchedulerTest {

    private final SubscriptionService subscriptionService = mock(SubscriptionService.class);
    private final SchedulerLogService schedulerLogService = mock(SchedulerLogService.class);
    private final SubscriptionScheduler scheduler =
        new SubscriptionScheduler(subscriptionService, schedulerLogService);

    @Test
    @DisplayName("하나가 실패해도 나머지를 처리하고 건수를 기록한다")
    void expireOverdueSubscriptions() {
        when(schedulerLogService.start(SchedulerJobName.SUBSCRIPTION_EXPIRE)).thenReturn(10);
        when(subscriptionService.findOverdueIds(any())).thenReturn(List.of(1, 2, 3));
        when(subscriptionService.expireOverdueSubscription(eq(1), any()))
            .thenThrow(new RuntimeException("테스트 오류"));
        when(subscriptionService.expireOverdueSubscription(eq(2), any())).thenReturn(true);
        when(subscriptionService.expireOverdueSubscription(eq(3), any())).thenReturn(false);   // 그사이 결제됨

        scheduler.expireOverdueSubscriptions();

        verify(schedulerLogService).finish(10, 1, 1);
    }
}
