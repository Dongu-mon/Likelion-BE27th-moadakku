package com.moadakku.payment.scheduler;

import com.moadakku.common.enums.SchedulerJobName;
import com.moadakku.common.service.SchedulerLogService;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.repository.PaymentRepository;
import com.moadakku.payment.service.SubscriptionPaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

// 매일 10시에 정기결제를 하고 실패한 결제는 유예 3일 동안 10시·12시·14시에 다시 시도한다
@Slf4j
@Component
public class BillingScheduler {

    private static final String SEOUL = "Asia/Seoul";

    private final SubscriptionPaymentService subscriptionPaymentService;
    private final PaymentRepository paymentRepository;
    private final SchedulerLogService schedulerLogService;

    public BillingScheduler(SubscriptionPaymentService subscriptionPaymentService,
                            PaymentRepository paymentRepository,
                            SchedulerLogService schedulerLogService) {
        this.subscriptionPaymentService = subscriptionPaymentService;
        this.paymentRepository = paymentRepository;
        this.schedulerLogService = schedulerLogService;
    }

    @Scheduled(cron = "0 0 10 * * *", zone = SEOUL)
    public void runMorning() {
        payMorning(LocalDateTime.now(ZoneId.of(SEOUL)));
    }

    @Scheduled(cron = "0 0 12,14 * * *", zone = SEOUL)
    public void runAfternoon() {
        payAfternoon(LocalDateTime.now(ZoneId.of(SEOUL)));
    }


    void payMorning(LocalDateTime now) {
        run(SchedulerJobName.PAYMENT_RETRY, now, () -> paymentRepository.findRetrySubscriptionIds(now));
        run(SchedulerJobName.RECURRING_PAYMENT, now,
            () -> paymentRepository.findDueSubscriptionIds(now.toLocalDate()));
    }


    void payAfternoon(LocalDateTime now) {
        run(SchedulerJobName.PAYMENT_RETRY, now, () -> Stream.concat(
            paymentRepository.findRetrySubscriptionIds(now).stream(),
            paymentRepository.findDueSubscriptionIds(now.toLocalDate()).stream()).distinct().toList());
    }

    private void run(SchedulerJobName jobName, LocalDateTime now, Supplier<List<Integer>> findTargets) {
        Integer logId = schedulerLogService.start(jobName);
        int successCount = 0;
        int failCount = 0;

        try {
            for (Integer subscriptionId : findTargets.get()) {
                try {
                    if (subscriptionPaymentService.payRenewal(subscriptionId, now).isPresent()) {
                        successCount++;
                    }
                } catch (TossPaymentRejectedException exception) {
                    failCount++;
                    log.info("정기결제가 거절됐습니다. subscriptionId={}, failCode={}",
                        subscriptionId, exception.getFailCode());
                } catch (RuntimeException exception) {

                    failCount++;
                    log.error("정기결제를 처리하지 못했습니다. subscriptionId={}", subscriptionId, exception);
                }
            }
            schedulerLogService.finish(logId, successCount, failCount);
        } catch (RuntimeException exception) {
            log.error("결제 작업이 중단됐습니다. jobName={}", jobName, exception);
            schedulerLogService.fail(logId, "결제 작업 중단: " + exception.getClass().getSimpleName());
        }
    }
}
