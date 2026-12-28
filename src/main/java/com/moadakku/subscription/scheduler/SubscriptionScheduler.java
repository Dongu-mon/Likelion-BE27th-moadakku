package com.moadakku.subscription.scheduler;

import com.moadakku.common.enums.SchedulerJobName;
import com.moadakku.common.service.SchedulerLogService;
import com.moadakku.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;

// 매일 0시에 기간이 끝난 구독을 만료한다
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionScheduler {

    private static final String SEOUL = "Asia/Seoul";

    private final SubscriptionService subscriptionService;
    private final SchedulerLogService schedulerLogService;

    @Scheduled(cron = "0 0 0 * * *", zone = SEOUL)
    public void expireOverdueSubscriptions() {
        Integer logId = schedulerLogService.start(SchedulerJobName.SUBSCRIPTION_EXPIRE);
        int successCount = 0;
        int failCount = 0;

        try {
            LocalDateTime now = LocalDateTime.now(ZoneId.of(SEOUL));
            for (Integer subscriptionId : subscriptionService.findOverdueIds(now)) {
                try {
                    if (subscriptionService.expireOverdueSubscription(subscriptionId, now)) {
                        successCount++;
                    }
                } catch (RuntimeException exception) {
                    // 하나가 실패해도 나머지는 계속 처리한다
                    failCount++;
                    log.error("구독 만료에 실패했습니다. subscriptionId={}", subscriptionId, exception);
                }
            }
            schedulerLogService.finish(logId, successCount, failCount);
        } catch (RuntimeException exception) {
            log.error("구독 만료 작업이 중단됐습니다.", exception);
            schedulerLogService.fail(logId, "구독 만료 작업 중단: " + exception.getClass().getSimpleName());
        }
    }
}
