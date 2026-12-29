package com.moadakku.reco.service;

import com.moadakku.subscription.service.SubscriptionService;
import com.moadakku.color.entity.Color;
import com.moadakku.color.repository.ColorRepository;
import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.entity.ProductColor;
import com.moadakku.product.entity.ProductTheme;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.repository.UserProductRepository;
import com.moadakku.reco.config.RecoProperties;
import com.moadakku.reco.dto.RecoEligibilityDto;
import com.moadakku.reco.dto.RecoItemDto;
import com.moadakku.reco.dto.RecoAlternativesResponseDto;
import com.moadakku.reco.dto.RecoLoadDto;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.reco.dto.RecoResultDto;
import com.moadakku.reco.entity.RecoCombination;
import com.moadakku.reco.entity.RecoCombinationProduct;
import com.moadakku.reco.entity.RecoSession;
import com.moadakku.reco.entity.RecoType;
import com.moadakku.reco.repository.RecoCombinationProductRepository;
import com.moadakku.reco.repository.RecoCombinationRepository;
import com.moadakku.reco.repository.RecoItemQueryRepository;
import com.moadakku.reco.repository.RecoProductColorRepository;
import com.moadakku.reco.repository.RecoProductThemeRepository;
import com.moadakku.reco.repository.RecoSessionRepository;
import com.moadakku.reco.support.RecoGroup;
import com.moadakku.reco.support.RecoScorer;
import com.moadakku.reco.support.RecoScorer.Preference;
import com.moadakku.reco.support.RecoScorer.Tags;
import com.moadakku.reco.support.RecoScorer.Weights;
import com.moadakku.theme.entity.Theme;
import com.moadakku.theme.repository.ThemeRepository;
import com.moadakku.user.entity.UserPreference;
import com.moadakku.user.repository.UserPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// 기준 문구 1개를 고르면 보유 중 문구에서 3개를 골라 조합 1개를 추천한다. 추천 결과는 저장한다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RecoService {

    // 기준 문구 말고 추천하는 문구 수
    private static final int PICK_COUNT = 3;
    // 기준 문구와 어울리는 순으로 이만큼만 남겨서 3개씩 짝을 짓는다 (보유 문구가 많아도 느려지지 않게)
    private static final int CANDIDATE_LIMIT = 30;

    private final UserProductRepository userProductRepository;
    private final RecoItemQueryRepository itemQueryRepository;
    private final RecoProductColorRepository colorTagRepository;
    private final RecoProductThemeRepository themeTagRepository;
    private final ColorRepository colorRepository;
    private final ThemeRepository themeRepository;
    private final UserPreferenceRepository userPreferenceRepository;
    private final RecoSessionRepository sessionRepository;
    private final RecoCombinationRepository combinationRepository;
    private final RecoCombinationProductRepository combinationProductRepository;
    private final RecoProperties properties;
    private final RecoPolicy recoPolicy;
    private final SubscriptionService subscriptionService;

    // ───────────── 이용 조건 ─────────────

    // 조합 추천 가능 여부: 보유 문구 수와 오늘 남은 무료 횟수 (조회만 하고 횟수를 줄이지 않는다)
    public RecoEligibilityDto getEligibility(Integer userId) {
        int owned = findRecommendable(userId).size();
        int min = properties.minOwned();
        Integer remaining = recoPolicy.remainingCount(userId);

        String reason = null;
        if (owned < min) {
            reason = "조합 추천이 불가능합니다 (현재 " + owned + "/" + min + "개)";
        } else if (remaining != null && remaining <= 0) {
            reason = "오늘 무료 추천 횟수를 모두 사용했어요.";
        }
        return new RecoEligibilityDto(reason == null, owned, remaining, recoPolicy.isPlusMember(userId), reason);
    }

    // 오늘 남은 무료 횟수. 무제한이면 null
    public Integer getRemainingCount(Integer userId) {
        return recoPolicy.remainingCount(userId);
    }

    // 세션의 조합 id. 없으면 null
    public Integer getCombinationId(Integer sessionId) {
        return combinationRepository.findFirstByRecoSessionIdOrderByIdAsc(sessionId)
            .map(RecoCombination::getId)
            .orElse(null);
    }

    // 기준 문구로 고를 수 있는 문구 (보유 중이고 다이어리/노트가 아닌 것)
    public List<RecoItemDto> getBaseCandidates(Integer userId) {
        return findRecommendable(userId).stream().map(RecoItemDto::from).toList();
    }

    // 기준 문구 선택 화면의 검색·필터. 비어 있는 조건은 쓰지 않는다
    public List<RecoItemDto> getBaseCandidates(Integer userId, String keyword, ProductCategory category,
                                               Integer colorId, Integer themeId) {
        String word = keyword == null ? "" : keyword.trim().toLowerCase();
        List<UserProductItemResponseDto> items = findRecommendable(userId).stream()
            .filter(item -> word.isEmpty()
                || item.name().toLowerCase().contains(word)
                || (item.artistName() != null && item.artistName().toLowerCase().contains(word)))
            .filter(item -> category == null || item.category() == category)
            .toList();
        if (colorId != null || themeId != null) {
            Map<Integer, Tags> tags = loadTags(items);
            items = items.stream()
                .filter(item -> colorId == null || tags.get(item.productId()).colors().containsKey(colorId))
                .filter(item -> themeId == null || tags.get(item.productId()).themes().contains(themeId))
                .toList();
        }
        return items.stream().map(RecoItemDto::from).toList();
    }

    // ───────────── 대체 문구 추천 (플러스, FUNC-RECO-019~021) ─────────────

    // 조합에서 바꿀 문구와 같은 종류의 보유 문구를, 바꿨을 때 조합 점수가 높은 순으로 최대 3개 보여 준다
    // 기준 문구와 조합의 다른 문구는 후보에서 뺀다 (갖고 싶음·소진·다이어리/노트는 findRecommendable에서 이미 빠진다)
    public RecoAlternativesResponseDto getAlternatives(Integer userId, Integer combinationId, Integer replaceItemId) {
        return getAlternatives(userId, combinationId, replaceItemId, null);
    }

    // replaceItemId는 저장된 조합의 문구(처음 추천된 것)로 자리를 가리킨다. 이미 한 번 바꾼 자리도 같은 값으로 다시 바꿀 수 있다
    // currentItemIds는 지금 화면의 [기준, 추천 1, 2, 3]. 있으면 그 4개를 후보에서 빼고 그 조합 기준으로 점수를 매긴다 (같은 종류 두 자리를 바꿔도 중복되지 않는다)
    public RecoAlternativesResponseDto getAlternatives(Integer userId, Integer combinationId, Integer replaceItemId,
                                                       List<Integer> currentItemIds) {
        if (!recoPolicy.isPlusMember(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "모꾸 플러스 전용 기능입니다.");
        }
        RecoLoadDto combination = getCombinationForUsage(userId, combinationId);   // 내 조합이 아니면 404
        List<Integer> saved = combination.itemIds();                                // [기준, 추천 1, 2, 3]
        int slot = replaceItemId == null ? -1 : saved.indexOf(replaceItemId);
        if (slot < 1) {   // 0은 기준 문구, -1은 조합에 없는 문구
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조합에서 바꿀 수 있는 문구가 아니에요.");
        }
        List<Integer> ids = saved;                                                  // 지금 조합
        if (currentItemIds != null && !currentItemIds.isEmpty()) {
            if (currentItemIds.size() != saved.size() || currentItemIds.contains(null)
                || new HashSet<>(currentItemIds).size() != saved.size()
                || !currentItemIds.get(0).equals(saved.get(0))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "현재 조합 정보가 올바르지 않아요.");
            }
            ids = currentItemIds;
        }

        List<UserProductItemResponseDto> owned = findRecommendable(userId);
        Map<Integer, UserProductItemResponseDto> byId = owned.stream()
            .collect(Collectors.toMap(UserProductItemResponseDto::userProductId, item -> item));
        if (!byId.keySet().containsAll(saved) || !byId.keySet().containsAll(ids)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "조합의 문구 중 더 이상 보유 중이 아닌 문구가 있어요.");
        }
        UserProductItemResponseDto replaced = byId.get(replaceItemId);
        final List<Integer> current = ids;
        List<UserProductItemResponseDto> candidates = owned.stream()
            .filter(item -> item.category() == replaced.category())
            .filter(item -> !current.contains(item.userProductId()))   // 지금 조합에 들어 있는 문구는 뺀다
            .toList();
        String categoryName = replaced.category() == null ? "" : replaced.category().getDisplayName();
        if (candidates.isEmpty()) {
            return new RecoAlternativesResponseDto(List.of(), "바꿀 수 있는 같은 종류(" + categoryName + ")의 다른 보유 문구가 없어요.");
        }

        Map<Integer, Tags> tags = loadTags(owned);
        Preference preference = findPreference(userId)
            .map(p -> new Preference(p.getColor().getId(), p.getTheme().getId())).orElse(null);
        Set<Integer> recent = new HashSet<>(combinationProductRepository.findRecentUserProductIds(
            userId, LocalDateTime.now().minusDays(properties.recentDays())));
        Weights weights = new Weights(properties.colorWeight(), properties.themeWeight(), properties.varietyWeight());
        Tags baseTags = tags.get(byId.get(ids.get(0)).productId());
        List<Tags> others = new ArrayList<>();
        for (int i = 1; i < ids.size(); i++) {
            if (i != slot) {   // 바꿀 자리를 뺀 나머지는 지금 보이는 문구로 점수를 계산한다
                others.add(tags.get(byId.get(ids.get(i)).productId()));
            }
        }

        List<RecoItemDto> top = candidates.stream()
            .sorted(Comparator
                .comparingDouble((UserProductItemResponseDto c) -> {
                    List<Tags> picks = new ArrayList<>(others);
                    picks.add(tags.get(c.productId()));
                    return RecoScorer.score(baseTags, picks, preference, weights)
                        - (recent.contains(c.userProductId()) ? properties.recentPenalty() : 0);
                })
                .reversed()
                .thenComparing(UserProductItemResponseDto::userProductId))
            .limit(3)
            .map(RecoItemDto::from)
            .toList();
        return new RecoAlternativesResponseDto(top, "같은 종류(" + categoryName + ")의 보유 문구 중 이 조합과 잘 어울리는 순서예요.");
    }

    // ───────────── 추천 ─────────────

    // 회원이 기준 문구를 골라 받는 조합 추천. 조건을 못 채우면 400, 고를 수 없는 문구면 404
    @Transactional
    public Integer createCombination(Integer userId, Integer baseUserProductId) {
        return create(userId, baseUserProductId, RecoType.COMBINATION, true)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "조합을 만들 문구가 부족해요."));
    }

    // 주간 잠자는 문구에서 쓰는 활용 조합. 만들 수 없으면 비어 있는 값을 돌려주고 오류로 보지 않는다
    @Transactional
    public Optional<Integer> createWeeklyCombination(Integer userId, Integer baseUserProductId) {
        return create(userId, baseUserProductId, RecoType.SLEEP, false);
    }

    // 오늘 마지막으로 받은 조합 추천. 없으면 null (화면을 새로 열어도 받은 추천을 다시 보여 준다)
    public RecoResultDto getTodayResult(Integer userId) {
        LocalDateTime since = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).atStartOfDay();
        return sessionRepository
            .findFirstByUserIdAndRecoTypeAndCreatedAtGreaterThanEqualOrderByIdDesc(userId, RecoType.COMBINATION, since)
            .map(session -> getResult(userId, session.getId()))
            .orElse(null);
    }

    // 사용 기록에 불러올 조합: 내 조합이 아니면 404
    public RecoLoadDto getCombinationForUsage(Integer userId, Integer combinationId) {
        RecoCombination combination = combinationRepository.findById(combinationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "추천 조합을 찾을 수 없어요."));
        RecoSession session = sessionRepository.findByIdAndUserId(combination.getRecoSessionId(), userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "추천 조합을 찾을 수 없어요."));
        List<Integer> ids = new ArrayList<>();
        ids.add(session.getBaseItemId());
        combinationProductRepository.findAllByRecoCombinationIdOrderByIdAsc(combination.getId())
            .forEach(product -> ids.add(product.getUserProductId()));
        return new RecoLoadDto(combination.getId(), ids);
    }

    // 가장 최근에 받은 조합 추천. 없으면 null
    public RecoLoadDto getLatestCombinationForUsage(Integer userId) {
        return sessionRepository.findFirstByUserIdAndRecoTypeOrderByIdDesc(userId, RecoType.COMBINATION)
            .flatMap(session -> combinationRepository.findFirstByRecoSessionIdOrderByIdAsc(session.getId()))
            .map(combination -> getCombinationForUsage(userId, combination.getId()))
            .orElse(null);
    }

    // 저장된 추천 결과 조회. 내 추천이 아니면 404
    public RecoResultDto getResult(Integer userId, Integer sessionId) {
        RecoSession session = sessionRepository.findByIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "추천 결과를 찾을 수 없어요."));
        RecoCombination combination = combinationRepository.findFirstByRecoSessionIdOrderByIdAsc(sessionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "추천 결과를 찾을 수 없어요."));
        List<Integer> pickIds = combinationProductRepository
            .findAllByRecoCombinationIdOrderByIdAsc(combination.getId()).stream()
            .map(RecoCombinationProduct::getUserProductId)
            .toList();

        List<Integer> ids = new ArrayList<>(pickIds);
        ids.add(session.getBaseItemId());
        Map<Integer, UserProductItemResponseDto> items = itemQueryRepository.findByUserIdAndIds(userId, ids).stream()
            .collect(Collectors.toMap(UserProductItemResponseDto::userProductId, item -> item));
        UserProductItemResponseDto base = items.get(session.getBaseItemId());
        if (base == null || !items.keySet().containsAll(pickIds)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "추천 결과를 찾을 수 없어요.");
        }
        List<UserProductItemResponseDto> picks = pickIds.stream().map(items::get).toList();

        Map<Integer, Tags> tags = loadTags(items.values());
        UserPreference userPreference = findPreference(userId).orElse(null);
        Preference preference = userPreference == null
            ? null : new Preference(userPreference.getColor().getId(), userPreference.getTheme().getId());
        List<String> reasons = explain(tags.get(base.productId()),
            picks.stream().map(p -> tags.get(p.productId())).toList(), preference, userPreference);

        return new RecoResultDto(sessionId, combination.getId(), RecoItemDto.from(base),
            picks.stream().map(RecoItemDto::from).toList(), reasons);
    }

    // ───────────── 내부 ─────────────

    // strict가 true면 조건을 못 채울 때 예외, false면 빈 값. 성공하면 만든 세션 id
    private Optional<Integer> create(Integer userId, Integer baseUserProductId, RecoType type, boolean strict) {
        List<UserProductItemResponseDto> owned = findRecommendable(userId);

        if (owned.size() < properties.minOwned()) {
            if (strict) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "조합 추천이 불가능합니다 (현재 " + owned.size() + "/" + properties.minOwned() + "개)");
            }
            return Optional.empty();
        }
        Optional<UserProductItemResponseDto> baseOpt = owned.stream()
            .filter(item -> item.userProductId().equals(baseUserProductId))
            .findFirst();
        if (baseOpt.isEmpty()) {
            if (strict) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "기준으로 고를 수 없는 문구예요.");
            }
            return Optional.empty();
        }
        UserProductItemResponseDto base = baseOpt.get();
        List<UserProductItemResponseDto> candidates = owned.stream()
            .filter(item -> !item.userProductId().equals(baseUserProductId))
            .toList();
        if (candidates.size() < PICK_COUNT) {
            return Optional.empty();
        }
        // 일반 조합 추천만 하루 횟수를 센다. 조건 확인을 먼저 하므로 9개 보유 회원은 횟수가 줄지 않는다 (주간 활용 조합은 제외)
        boolean paid = false;
        if (type == RecoType.COMBINATION) {
            recoPolicy.assertWithinLimit(userId);
            paid = recoPolicy.isPaidCombination(userId);
        }

        Map<Integer, Tags> tags = loadTags(owned);
        Preference preference = findPreference(userId)
            .map(p -> new Preference(p.getColor().getId(), p.getTheme().getId())).orElse(null);
        Set<Integer> recent = new HashSet<>(combinationProductRepository.findRecentUserProductIds(
            userId, LocalDateTime.now().minusDays(properties.recentDays())));
        Weights weights = new Weights(properties.colorWeight(), properties.themeWeight(), properties.varietyWeight());
        Tags baseTags = tags.get(base.productId());

        // 기준 문구와 어울리는 순으로 후보를 줄인다 (최근 추천된 문구는 뒤로)
        List<UserProductItemResponseDto> top = candidates.stream()
            .sorted(Comparator
                .comparingDouble((UserProductItemResponseDto c) ->
                    RecoScorer.candidateAffinity(baseTags, tags.get(c.productId()), preference)
                        - (recent.contains(c.userProductId()) ? properties.recentPenalty() : 0))
                .reversed()
                .thenComparing(UserProductItemResponseDto::userProductId))
            .limit(CANDIDATE_LIMIT)
            .toList();

        // 후보 중 3개씩 짝지어 점수를 매기고 1위를 고른다
        UserProductItemResponseDto[] best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < top.size(); i++) {
            for (int j = i + 1; j < top.size(); j++) {
                for (int k = j + 1; k < top.size(); k++) {
                    UserProductItemResponseDto a = top.get(i);
                    UserProductItemResponseDto b = top.get(j);
                    UserProductItemResponseDto c = top.get(k);
                    double score = RecoScorer.score(baseTags,
                        List.of(tags.get(a.productId()), tags.get(b.productId()), tags.get(c.productId())),
                        preference, weights);
                    // 최근 7일 안에 추천됐던 문구는 하나당 감점
                    long recentCount = List.of(a, b, c).stream().filter(x -> recent.contains(x.userProductId())).count();
                    score -= properties.recentPenalty() * recentCount;
                    // 점수가 같으면 앞선 조합(후보 순서가 빠른 쪽)을 그대로 둔다
                    if (score > bestScore) {
                        bestScore = score;
                        best = new UserProductItemResponseDto[]{a, b, c};
                    }
                }
            }
        }
        if (best == null) {
            return Optional.empty();
        }

        RecoSession session = sessionRepository.save(new RecoSession(userId, base.userProductId(), type));
        if (type == RecoType.SLEEP || paid) {
            session.markPaidFeatureUsed();   // 주간 잠자는 문구 추천, 무료 횟수를 넘긴 플러스 조합 추천은 유료 기능
        }
        if (paid) {
            subscriptionService.recordPlusUse(userId);   // 환불 판단용 첫 사용 시각 (FUNC-SUB-026)
        }
        RecoCombination combination = combinationRepository.save(new RecoCombination(
            session.getId(), BigDecimal.valueOf(Math.max(0.0, Math.min(1.0, bestScore))).setScale(4, RoundingMode.HALF_UP)));
        for (UserProductItemResponseDto pick : best) {
            combinationProductRepository.save(new RecoCombinationProduct(combination.getId(), pick.userProductId()));
        }
        return Optional.of(session.getId());
    }

    // 보유 중이고 다이어리/노트가 아닌 내 문구
    private List<UserProductItemResponseDto> findRecommendable(Integer userId) {
        return userProductRepository.findItems(userId, UserProductStatus.ACTIVE).stream()
            .filter(item -> RecoGroup.isRecommendable(item.category()))
            .toList();
    }

    private Optional<UserPreference> findPreference(Integer userId) {
        return userPreferenceRepository.findByUser_Id(userId);
    }

    // 추천 이유 (최대 3개). 화면에는 점수 대신 이 문장만 보여 준다
    private List<String> explain(Tags base, List<Tags> picks, Preference preference, UserPreference userPreference) {
        Map<Integer, String> colorNames = colorRepository.findAll().stream()
            .collect(Collectors.toMap(Color::getId, Color::getName));
        Map<Integer, String> themeNames = themeRepository.findAll().stream()
            .collect(Collectors.toMap(Theme::getId, Theme::getName));
        List<String> reasons = new ArrayList<>();

        // 기준 문구와 가장 많은 추천 문구가 함께 가진 색상·테마
        Map<Integer, Integer> colorCount = new HashMap<>();
        picks.forEach(p -> p.colors().keySet().stream().filter(id -> base.colors().containsKey(id))
            .forEach(id -> colorCount.merge(id, 1, Integer::sum)));
        colorCount.entrySet().stream()
            .max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
            .ifPresent(e -> reasons.add("기준 문구와 같은 " + colorNames.get(e.getKey()) + " 색상이 "
                + e.getValue() + "개 들어 있어요."));

        Map<Integer, Integer> themeCount = new HashMap<>();
        picks.forEach(p -> p.themes().stream().filter(id -> base.themes().contains(id))
            .forEach(id -> themeCount.merge(id, 1, Integer::sum)));
        themeCount.entrySet().stream()
            .max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
            .ifPresent(e -> reasons.add(themeNames.get(e.getKey()) + " 테마로 분위기가 이어져요."));

        if (preference != null && userPreference != null) {
            long colorMatched = picks.stream().filter(t -> RecoScorer.hasPreferredColor(t, preference)).count();
            if (colorMatched > 0) {
                reasons.add("선호 색상 " + userPreference.getColor().getName() + " 문구가 " + colorMatched + "개 들어 있어요.");
            }
            long themeMatched = picks.stream().filter(t -> RecoScorer.hasPreferredTheme(t, preference)).count();
            if (themeMatched > 0) {
                reasons.add("선호 테마 " + userPreference.getTheme().getName() + " 문구가 " + themeMatched + "개 들어 있어요.");
            }
        }

        Set<RecoGroup> groups = new HashSet<>();
        groups.add(base.group());
        picks.forEach(p -> groups.add(p.group()));
        if (groups.size() >= 3) {
            reasons.add("종류가 다양해서 한 장에 같이 쓰기 좋아요.");
        }
        if (reasons.isEmpty()) {
            reasons.add("보유 중인 문구 가운데 가장 잘 어울리는 조합이에요.");
        }
        return reasons.size() > 3 ? List.copyOf(reasons.subList(0, 3)) : List.copyOf(reasons);
    }

    // 문구마다 색상(비율)·테마·추천 분류를 모은다. 쿼리는 색상 1번, 테마 1번이다
    private Map<Integer, Tags> loadTags(java.util.Collection<UserProductItemResponseDto> items) {
        List<Integer> productIds = items.stream().map(UserProductItemResponseDto::productId).distinct().toList();

        Map<Integer, Map<Integer, Double>> colors = new HashMap<>();
        for (ProductColor pc : colorTagRepository.findAllByProductIdIn(productIds)) {
            colors.computeIfAbsent(pc.getProductId(), id -> new LinkedHashMap<>())
                .merge(pc.getColorId(), pc.getColorRatio().doubleValue(), Double::sum);
        }
        Map<Integer, Set<Integer>> themes = new HashMap<>();
        for (ProductTheme pt : themeTagRepository.findAllByProductIdIn(productIds)) {
            themes.computeIfAbsent(pt.getProductId(), id -> new HashSet<>()).add(pt.getThemeId());
        }

        Map<Integer, Tags> result = new HashMap<>();
        for (UserProductItemResponseDto item : items) {
            result.put(item.productId(), new Tags(
                colors.getOrDefault(item.productId(), Map.of()),
                themes.getOrDefault(item.productId(), Set.of()),
                RecoGroup.of(item.category())));
        }
        return result;
    }
}
