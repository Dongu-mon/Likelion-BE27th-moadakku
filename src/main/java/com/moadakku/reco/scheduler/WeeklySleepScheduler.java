package com.moadakku.reco.scheduler;

import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.service.NotificationService;
import com.moadakku.product.entity.SleepSetting;
import com.moadakku.reco.repository.WeeklyTargetRepository;
import com.moadakku.reco.service.RecoPolicy;
import com.moadakku.reco.service.SleepWeeklyService;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

// 매일 오전 9시(한국 시간)에 실행: 오늘이 추천 요일인 회원에게 주간 잠자는 문구와 활용 조합을 만들고 알림을 보낸다
// FUNC-SLEEP-005, FUNC-NOTI-012. 회원마다 따로 처리해서 한 명이 실패해도 나머지는 계속한다
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "moadakku.reco", name = "weekly-scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class WeeklySleepScheduler {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    // 설정을 저장하지 않은 회원의 추천 요일 (sleep_setting 기본값)
    private static final DayOfWeek DEFAULT_WEEKDAY = new SleepSetting(0).getRecoWeekday();

    private final WeeklyTargetRepository targetRepository;
    private final SleepWeeklyService sleepWeeklyService;
    private final RecoPolicy recoPolicy;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    @Scheduled(cron = "${moadakku.reco.weekly-cron:0 0 9 * * *}", zone = "${app.scheduler.time-zone:Asia/Seoul}")
    public void run() {
        int count = runFor(LocalDate.now(KST));
        log.info("주간 잠자는 문구 추천 실행 완료: 새로 만든 회원 {}명", count);
    }

    // 날짜를 받아 실행한다 (시험할 때 바로 부를 수 있다). 새로 추천을 만든 회원 수를 돌려준다
    public int runFor(LocalDate today) {
        List<Integer> targets = new ArrayList<>(targetRepository.findUserIdsByWeekday(today.getDayOfWeek(), UserStatus.ACTIVE));
        if (today.getDayOfWeek() == DEFAULT_WEEKDAY) {
            targets.addAll(targetRepository.findUserIdsWithoutSetting(UserStatus.ACTIVE));
        }

        int done = 0;
        for (Integer userId : targets) {
            try {
                if (!recoPolicy.canUseWeekly(userId)) {
                    continue;   // 플러스가 아니면 만들지 않는다
                }
                SleepWeeklyService.Generated result = sleepWeeklyService.generate(userId, today);
                if (result.createdCount() > 0) {
                    done++;
                    notify(userId, result);
                }
            } catch (RuntimeException e) {
                log.warn("주간 잠자는 문구 추천 실패: userId={}", userId, e);
            }
        }
        return done;
    }

    // 알림 수신을 끈 회원에게는 NotificationService가 알림을 만들지 않는다 (설정이 없으면 받는다)
    private void notify(Integer userId, SleepWeeklyService.Generated result) {
        try {
            userRepository.findById(userId).ifPresent(user -> notificationService.send(
                user, null, NotificationTypeCode.WEEKLY_SLEEP_RECO, result.firstSessionId(),
                "이번 주 잠자는 문구 추천이 도착했어요. 오래 쓰지 않은 문구로 만든 조합을 확인해 보세요."));
        } catch (RuntimeException e) {
            log.warn("주간 추천 알림 실패: userId={}", userId, e);
        }
    }
}
