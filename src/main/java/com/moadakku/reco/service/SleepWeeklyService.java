package com.moadakku.reco.service;

import com.moadakku.product.dto.SleepSettingDto;
import com.moadakku.product.dto.SleepWeeklyItemDto;
import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.service.SleepProductService;
import com.moadakku.reco.config.RecoProperties;
import com.moadakku.reco.dto.WeeklySleepCardDto;
import com.moadakku.reco.dto.WeeklySleepDto;
import com.moadakku.reco.entity.RecoSession;
import com.moadakku.reco.entity.RecoType;
import com.moadakku.reco.repository.RecoItemQueryRepository;
import com.moadakku.reco.repository.RecoSessionRepository;
import com.moadakku.reco.support.RecoGroup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// 주간 잠자는 문구 추천: 이번 주 문구 최대 3개와, 각 문구를 기준으로 만든 활용 조합 (SLEEP-004~008)
// 활용 조합은 일반 조합 추천을 다시 쓰고 추천 횟수는 줄이지 않는다
@Service
@RequiredArgsConstructor
@Transactional
public class SleepWeeklyService {

    // 한 주에 추천하는 문구 수 (SLEEP-006)
    private static final int WEEKLY_LIMIT = 3;

    private final SleepProductService sleepProductService;
    private final RecoService recoService;
    private final RecoSessionRepository sessionRepository;
    private final RecoItemQueryRepository itemQueryRepository;
    private final RecoProperties properties;

    // 스케줄러가 한 회원에게 만든 결과: 새로 만든 조합 수와 첫 세션 ID(알림 이동용)
    public record Generated(int createdCount, Integer firstSessionId) {
    }

    // 주간 추천 생성 (SLEEP-005~007): 이번 주기에 아직 조합이 없는 문구에만 만든다. 여러 번 실행해도 중복되지 않는다
    public Generated generate(Integer userId, LocalDate today) {
        LocalDate cycleStart = cycleStart(userId, today);
        int created = 0;
        Integer first = null;
        for (UserProductItemResponseDto item : sleepProductService.getSleepingProducts(userId).stream().limit(WEEKLY_LIMIT).toList()) {
            if (findCycleSession(userId, item.userProductId(), cycleStart) != null) {
                continue;
            }
            Integer sessionId = recoService.createWeeklyCombination(userId, item.userProductId()).orElse(null);
            if (sessionId != null) {
                created++;
                first = first == null ? sessionId : first;
            }
        }
        return new Generated(created, first);
    }

    // 이번 주 추천 화면 (SLEEP-008). 스케줄러가 만든 결과를 보여 준다.
    // weekly-create-on-view=true(기본은 false)이면 스케줄러가 안 돌았을 때를 위해 아직 없는 조합을 지금 만든다
    public WeeklySleepDto getWeekly(Integer userId, LocalDate today) {
        SleepSettingDto setting = sleepProductService.getSetting(userId);
        LocalDate cycleStart = today.with(TemporalAdjusters.previousOrSame(setting.weekday()));
        List<UserProductItemResponseDto> targets = weeklyTargets(userId);

        List<WeeklySleepCardDto> cards;
        if (properties.weeklyCreateOnView()) {
            cards = targets.stream()
                .limit(WEEKLY_LIMIT)
                .map(item -> new WeeklySleepCardDto(
                    SleepWeeklyItemDto.of(item, today), findOrCreateCombination(userId, item.userProductId(), cycleStart)))
                .toList();
        } else {
            // 스케줄러가 이번 주기에 아직 안 돌았으면(저장된 조합이 없으면) 카드를 비워 "만들어져요" 안내를 보여 준다
            // 돌았다면 지금 잠자는 문구 앞의 3개를 보여 주고, 조합을 만들지 못한 문구는 조합 없이 보여 준다
            // 추천을 만든 뒤에 사용·소진한 문구는 잠자는 문구가 아니라서 여기서 자연히 빠진다
            Map<Integer, Integer> stored = storedSessionIds(userId, cycleStart);
            cards = stored.isEmpty()
                ? List.of()
                : targets.stream()
                    .limit(WEEKLY_LIMIT)
                    .map(item -> new WeeklySleepCardDto(SleepWeeklyItemDto.of(item, today), stored.get(item.userProductId())))
                    .toList();
        }
        return new WeeklySleepDto(setting, cards, Math.max(0, targets.size() - cards.size()));
    }

    // 주간 추천 대상 후보: 잠자는 문구 중 조합의 기준이 될 수 있는 문구만 (다이어리/노트는 조합 추천 대상이 아니라서 뺀다)
    private List<UserProductItemResponseDto> weeklyTargets(Integer userId) {
        return sleepProductService.getSleepingProducts(userId).stream()
            .filter(item -> RecoGroup.isRecommendable(item.category()))
            .toList();
    }

    // 이번 주기에 만든 조합: 기준 문구 ID → 세션 ID (같은 문구가 여러 개면 가장 나중 것)
    private Map<Integer, Integer> storedSessionIds(Integer userId, LocalDate cycleStart) {
        return sessionRepository
            .findAllByUserIdAndRecoTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByIdAsc(
                userId, RecoType.SLEEP, cycleStart.atStartOfDay(), cycleStart.plusDays(7).atStartOfDay()).stream()
            .collect(Collectors.toMap(RecoSession::getBaseItemId, RecoSession::getId, (first, second) -> second));
    }

    // 저장된 주간 결과 조회: from부터 7일 동안 만들어 둔 결과만 읽고, 새로 만들지 않는다
    public List<WeeklySleepCardDto> getStoredWeek(Integer userId, LocalDate from, LocalDate today) {
        List<RecoSession> sessions = sessionRepository
            .findAllByUserIdAndRecoTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByIdAsc(
                userId, RecoType.SLEEP, from.atStartOfDay(), from.plusDays(7).atStartOfDay());
        if (sessions.isEmpty()) {
            return List.of();
        }
        Map<Integer, UserProductItemResponseDto> items = itemQueryRepository
            .findByUserIdAndIds(userId, sessions.stream().map(RecoSession::getBaseItemId).distinct().toList()).stream()
            .collect(Collectors.toMap(UserProductItemResponseDto::userProductId, Function.identity()));
        return sessions.stream()
            .filter(session -> items.containsKey(session.getBaseItemId()))
            .map(session -> new WeeklySleepCardDto(
                SleepWeeklyItemDto.of(items.get(session.getBaseItemId()), today), session.getId()))
            .toList();
    }

    // 이번 주기는 가장 최근에 지난 추천 요일(오늘이 추천 요일이면 오늘)부터 시작한다
    private LocalDate cycleStart(Integer userId, LocalDate today) {
        return today.with(TemporalAdjusters.previousOrSame(sleepProductService.getSetting(userId).weekday()));
    }

    private Integer findCycleSession(Integer userId, Integer userProductId, LocalDate cycleStart) {
        return sessionRepository
            .findFirstByUserIdAndRecoTypeAndBaseItemIdAndCreatedAtGreaterThanEqualOrderByIdDesc(
                userId, RecoType.SLEEP, userProductId, cycleStart.atStartOfDay())
            .map(RecoSession::getId)
            .orElse(null);
    }

    // 이번 주기에 이 문구로 만든 조합이 있으면 그것을, 없으면 새로 만든다. 만들 수 없으면 null
    private Integer findOrCreateCombination(Integer userId, Integer userProductId, LocalDate cycleStart) {
        Integer existing = findCycleSession(userId, userProductId, cycleStart);
        return existing != null ? existing : recoService.createWeeklyCombination(userId, userProductId).orElse(null);
    }
}
