package com.moadakku.reco.service;

import com.moadakku.product.dto.SleepSettingDto;
import com.moadakku.product.dto.SleepWeeklyItemDto;
import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.service.SleepProductService;
import com.moadakku.reco.dto.WeeklySleepCardDto;
import com.moadakku.reco.dto.WeeklySleepDto;
import com.moadakku.reco.entity.RecoSession;
import com.moadakku.reco.entity.RecoType;
import com.moadakku.reco.repository.RecoItemQueryRepository;
import com.moadakku.reco.repository.RecoSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// 주간 잠자는 문구 추천: 이번 주 문구 최대 3개와, 각 문구를 기준으로 만든 활용 조합 (SLEEP-006~008)
// 활용 조합은 일반 조합 추천을 다시 쓰고 추천 횟수는 줄이지 않는다
@Service
@RequiredArgsConstructor
@Transactional
public class SleepWeeklyService {

    // 한 주에 추천하는 문구 수
    private static final int WEEKLY_LIMIT = 3;

    private final SleepProductService sleepProductService;
    private final RecoService recoService;
    private final RecoSessionRepository sessionRepository;
    private final RecoItemQueryRepository itemQueryRepository;

    // 이번 주 추천. 이번 주기에 아직 조합을 안 만든 문구는 지금 만들어 저장한다
    // (매일 9시 스케줄러가 생기면 스케줄러가 먼저 만들고, 여기서는 저장된 것을 그대로 보여 준다)
    public WeeklySleepDto getWeekly(Integer userId, LocalDate today) {
        SleepSettingDto setting = sleepProductService.getSetting(userId);
        // 이번 주기는 가장 최근에 지난 추천 요일(오늘이 추천 요일이면 오늘)부터 시작한다
        LocalDate cycleStart = today.with(TemporalAdjusters.previousOrSame(setting.weekday()));

        List<UserProductItemResponseDto> sleeping = sleepProductService.getSleepingProducts(userId);
        List<WeeklySleepCardDto> cards = sleeping.stream()
            .limit(WEEKLY_LIMIT)
            .map(item -> new WeeklySleepCardDto(
                SleepWeeklyItemDto.of(item, today),
                findOrCreateCombination(userId, item.userProductId(), cycleStart)))
            .toList();
        return new WeeklySleepDto(setting, cards, Math.max(0, sleeping.size() - cards.size()));
    }

    // 지난 주 조회: 그 주(weekStart 월요일부터 7일)에 이미 만들어 둔 결과만 읽고, 새로 만들지 않는다
    public List<WeeklySleepCardDto> getStoredWeek(Integer userId, LocalDate weekStart, LocalDate today) {
        List<RecoSession> sessions = sessionRepository
            .findAllByUserIdAndRecoTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByIdAsc(
                userId, RecoType.SLEEP, weekStart.atStartOfDay(), weekStart.plusDays(7).atStartOfDay());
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

    // 이번 주기에 이 문구로 만든 조합이 있으면 그것을, 없으면 새로 만든다. 만들 수 없으면 null
    private Integer findOrCreateCombination(Integer userId, Integer userProductId, LocalDate cycleStart) {
        return sessionRepository
            .findFirstByUserIdAndRecoTypeAndBaseItemIdAndCreatedAtGreaterThanEqualOrderByIdDesc(
                userId, RecoType.SLEEP, userProductId, cycleStart.atStartOfDay())
            .map(RecoSession::getId)
            .or(() -> recoService.createWeeklyCombination(userId, userProductId))
            .orElse(null);
    }
}
