package com.moadakku.reco.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.reco.dto.IdleCombinationDto;
import com.moadakku.reco.dto.IdleProductResponseDto;
import com.moadakku.reco.dto.RecoAlternativesRequestDto;
import com.moadakku.reco.dto.RecoAlternativesResponseDto;
import com.moadakku.reco.dto.RecoCombinationRequestDto;
import com.moadakku.reco.dto.RecoCombinationResponseDto;
import com.moadakku.reco.dto.RecoEligibilityDto;
import com.moadakku.reco.dto.RecoReferencePostsResponseDto;
import com.moadakku.reco.dto.RecoResultDto;
import com.moadakku.reco.dto.WeeklySleepCardDto;
import com.moadakku.reco.service.RecoPolicy;
import com.moadakku.reco.service.RecoService;
import com.moadakku.reco.service.ReferencePostService;
import com.moadakku.subscription.service.SubscriptionService;
import com.moadakku.reco.service.SleepWeeklyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.temporal.ChronoField;
import java.time.temporal.IsoFields;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 추천 API (API 명세서 v2.3)
//   POST /api/me/recommendations/combinations   보유 문구 조합 추천
//   GET  /api/me/recommendations/eligibility    조합 추천 가능 여부·잔여 횟수
//   GET  /api/me/recommendations/idle-product   주간 잠자는 문구 추천 조회
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/recommendations")
public class RecoApiController {

    private static final Pattern WEEK_PATTERN = Pattern.compile("^(\\d{4})-W(\\d{2})$");
    private static final int MAX_REQUEST_KEYS = 1000;

    private final RecoService recoService;
    private final SleepWeeklyService sleepWeeklyService;
    private final RecoPolicy recoPolicy;
    private final ReferencePostService referencePostService;
    private final SubscriptionService subscriptionService;

    // 회원별 잠금: 같은 회원의 추천 요청을 한 번에 하나씩 처리한다 (서버가 1대일 때)
    private final Map<Integer, Object> userLocks = new ConcurrentHashMap<>();
    // 임시: 같은 requestKey로 다시 온 요청을 알아보는 기록. 서버를 다시 켜면 사라진다 (reco_session에 키 컬럼이 없다)
    private final Map<String, Integer> requestKeys = new ConcurrentHashMap<>();

    @GetMapping("/eligibility")
    public ResponseEntity<RecoEligibilityDto> eligibility(@AuthenticationPrincipal UserPrincipal user) {
        return ResponseEntity.ok(recoService.getEligibility(user.getUserId()));
    }

    @PostMapping("/combinations")
    public ResponseEntity<RecoCombinationResponseDto> create(@AuthenticationPrincipal UserPrincipal user,
                                                             @RequestBody RecoCombinationRequestDto request) {
        if (request == null || request.baseItemId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "baseItemId를 보내 주세요.");
        }
        Integer userId = user.getUserId();

        // 빠르게 두 번 눌러도 횟수는 한 번만 센다: 먼저 온 요청이 저장을 마친 뒤에 다음 요청이 횟수를 확인한다
        synchronized (userLocks.computeIfAbsent(userId, id -> new Object())) {
            String key = requestKey(userId, request.requestKey());
            Integer sessionId = key == null ? null : requestKeys.get(key);

            if (sessionId == null) {
                sessionId = recoService.createCombination(userId, request.baseItemId());
                if (key != null) {
                    if (requestKeys.size() >= MAX_REQUEST_KEYS) {
                        requestKeys.clear();
                    }
                    requestKeys.put(key, sessionId);
                }
            }
            RecoResultDto result = recoService.getResult(userId, sessionId);
            // 같은 키를 다른 기준 문구로 다시 보냈다면 충돌
            if (!result.base().userProductId().equals(request.baseItemId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "같은 requestKey로 다른 문구를 요청했어요.");
            }
            return ResponseEntity.ok(RecoCombinationResponseDto.of(result, recoService.getRemainingCount(userId)));
        }
    }

    // 대체 문구 추천 (플러스): 조합에서 바꿀 문구와 같은 종류의 보유 문구를 최대 3개 돌려준다
    @PostMapping("/combinations/{combinationId}/alternatives")
    public ResponseEntity<RecoAlternativesResponseDto> alternatives(@AuthenticationPrincipal UserPrincipal user,
                                                                    @PathVariable Integer combinationId,
                                                                    @RequestBody RecoAlternativesRequestDto request) {
        if (request == null || request.replaceItemId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "replaceItemId를 보내 주세요.");
        }
        RecoAlternativesResponseDto response = recoService.getAlternatives(
            user.getUserId(), combinationId, request.replaceItemId(), request.currentItemIds());
        // 플러스 기능 사용 기록 (환불 판단용 first_used_at, FUNC-SUB-026)
        // RecoService는 읽기 전용 트랜잭션이라 기록은 여기서 따로 남긴다
        subscriptionService.recordPlusUse(user.getUserId());
        return ResponseEntity.ok(response);
    }

    // 참고 작품 추천 (플러스): 조합의 색상·테마와 비슷한 작품을 최대 6개 돌려준다. 결과는 저장하지 않는다
    @PostMapping("/combinations/{combinationId}/reference-posts")
    public ResponseEntity<RecoReferencePostsResponseDto> referencePosts(@AuthenticationPrincipal UserPrincipal user,
                                                                        @PathVariable Integer combinationId) {
        RecoReferencePostsResponseDto response = referencePostService.getReferencePosts(user.getUserId(), combinationId);
        subscriptionService.recordPlusUse(user.getUserId());   // 참고 작품 추천도 플러스 기능 사용 (FUNC-SUB-026)
        return ResponseEntity.ok(response);
    }

    // week를 안 보내면 이번 주(추천 요일 기준), 보내면 그 주에 저장된 결과만 읽는다 (예: 2026-W51)
    @GetMapping("/idle-product")
    public ResponseEntity<IdleProductResponseDto> idleProduct(@AuthenticationPrincipal UserPrincipal user,
                                                              @RequestParam(required = false) String week) {
        Integer userId = user.getUserId();
        if (!recoPolicy.canUseWeekly(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "주간 잠자는 문구 추천은 모꾸 플러스 회원만 볼 수 있어요.");
        }
        LocalDate today = LocalDate.now();

        List<WeeklySleepCardDto> cards;
        String weekLabel;
        if (week == null || week.isBlank()) {
            cards = sleepWeeklyService.getWeekly(userId, today).cards();
            weekLabel = weekLabel(today);
        } else {
            LocalDate weekStart = parseWeek(week);
            cards = sleepWeeklyService.getStoredWeek(userId, weekStart, today);
            weekLabel = weekLabel(weekStart);
        }

        // 주간 추천 조회는 플러스 기능 사용 (FUNC-SUB-026). 플러스 회원이 아니면 recordPlusUse가 아무것도 하지 않는다
        subscriptionService.recordPlusUse(userId);

        List<IdleCombinationDto> combinations = cards.stream()
            .filter(WeeklySleepCardDto::hasCombination)
            .map(card -> new IdleCombinationDto(
                recoService.getCombinationId(card.sessionId()), card.sessionId(), card.item().userProductId()))
            .toList();
        return ResponseEntity.ok(new IdleProductResponseDto(
            weekLabel, cards.stream().map(WeeklySleepCardDto::item).toList(), combinations));
    }

    private String requestKey(Integer userId, String requestKey) {
        return requestKey == null || requestKey.isBlank() ? null : userId + ":" + requestKey.strip();
    }

    // "2026-W51" → 그 주 월요일. 형식이 틀리거나 없는 주(W54 등)면 400
    private LocalDate parseWeek(String week) {
        Matcher matcher = WEEK_PATTERN.matcher(week.strip());
        if (!matcher.matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "week는 2026-W51 형식으로 보내 주세요.");
        }
        int year = Integer.parseInt(matcher.group(1));
        int weekNumber = Integer.parseInt(matcher.group(2));
        LocalDate firstWeek = LocalDate.of(year, 1, 4);   // 1월 4일은 항상 그 해의 첫 주에 든다
        if (weekNumber < 1 || weekNumber > firstWeek.range(IsoFields.WEEK_OF_WEEK_BASED_YEAR).getMaximum()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "없는 주예요: " + week);
        }
        return firstWeek.with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, weekNumber).with(ChronoField.DAY_OF_WEEK, 1);
    }

    private String weekLabel(LocalDate date) {
        return String.format("%d-W%02d", date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
    }
}
