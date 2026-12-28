package com.moadakku.reco.service;

import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.entity.ProductColor;
import com.moadakku.product.entity.ProductTheme;
import com.moadakku.reco.config.RecoProperties;
import com.moadakku.reco.dto.RecoLoadDto;
import com.moadakku.reco.dto.RecoReferencePostDto;
import com.moadakku.reco.dto.RecoReferencePostsResponseDto;
import com.moadakku.reco.dto.ReferenceCandidate;
import com.moadakku.reco.entity.RecoImageColor;
import com.moadakku.reco.entity.RecoImageTheme;
import com.moadakku.reco.repository.RecoImageColorRepository;
import com.moadakku.reco.repository.RecoImageThemeRepository;
import com.moadakku.reco.repository.RecoItemQueryRepository;
import com.moadakku.reco.repository.RecoProductColorRepository;
import com.moadakku.reco.repository.RecoProductThemeRepository;
import com.moadakku.reco.repository.ReferencePostRepository;
import com.moadakku.theme.entity.Theme;
import com.moadakku.theme.repository.ThemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// 참고 작품 추천 (플러스, FUNC-ART-013~015)
// 조합 문구 4개의 색상·테마와 작품 대표 사진의 색상·테마가 얼마나 닮았는지 계산해서 비슷한 작품을 최대 6개 보여 준다.
// 실제로 쓴 상품이 아니라 사진의 색상·테마 태그만 본다. 추천 결과는 저장하지 않는다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReferencePostService {

    // 한 번에 보여 주는 작품 수
    private static final int LIMIT = 6;
    // 유사도를 계산할 최근 작품 수 (작품이 아주 많아도 느려지지 않게)
    private static final int CANDIDATE_LIMIT = 500;
    private static final int CAPTION_LENGTH = 40;

    private final RecoService recoService;
    private final RecoPolicy recoPolicy;
    private final RecoProperties properties;
    private final RecoItemQueryRepository itemQueryRepository;
    private final RecoProductColorRepository productColorRepository;
    private final RecoProductThemeRepository productThemeRepository;
    private final ReferencePostRepository referencePostRepository;
    private final RecoImageColorRepository imageColorRepository;
    private final RecoImageThemeRepository imageThemeRepository;
    private final ThemeRepository themeRepository;

    // 조합의 색상·테마와 닮은 작품. 플러스가 아니면 403, 내 조합이 아니면 404
    public RecoReferencePostsResponseDto getReferencePosts(Integer userId, Integer combinationId) {
        if (!recoPolicy.isPlusMember(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "모꾸 플러스 전용 기능입니다.");
        }
        RecoLoadDto combination = recoService.getCombinationForUsage(userId, combinationId);

        Profile profile = profileOf(userId, combination.itemIds());
        if (profile.colors().isEmpty() && profile.themes().isEmpty()) {
            return new RecoReferencePostsResponseDto(List.of());
        }

        List<ReferenceCandidate> candidates = referencePostRepository.findCandidates(userId, PageRequest.of(0, CANDIDATE_LIMIT));
        if (candidates.isEmpty()) {
            return new RecoReferencePostsResponseDto(List.of());
        }
        List<Integer> imageIds = candidates.stream().map(ReferenceCandidate::postImageId).toList();
        Map<Integer, Map<Integer, Double>> imageColors = new HashMap<>();
        for (RecoImageColor ic : imageColorRepository.findAllByPostImageIdIn(imageIds)) {
            imageColors.computeIfAbsent(ic.getPostImageId(), id -> new HashMap<>())
                .merge(ic.getColorId(), ic.getColorRatio().doubleValue(), Double::sum);
        }
        Map<Integer, Set<Integer>> imageThemes = new HashMap<>();
        for (RecoImageTheme it : imageThemeRepository.findAllByPostImageIdIn(imageIds)) {
            imageThemes.computeIfAbsent(it.getPostImageId(), id -> new HashSet<>()).add(it.getThemeId());
        }

        double colorWeight = properties.colorWeight();
        double themeWeight = properties.themeWeight();
        List<Scored> scored = new ArrayList<>();
        for (ReferenceCandidate candidate : candidates) {
            double color = colorSimilarity(profile.colors(), imageColors.getOrDefault(candidate.postImageId(), Map.of()));
            double theme = themeMatch(profile.themes(), imageThemes.getOrDefault(candidate.postImageId(), Set.of()));
            double score = (colorWeight * color + themeWeight * theme) / (colorWeight + themeWeight);
            if (score > 0) {
                scored.add(new Scored(candidate, color, theme, score));
            }
        }
        if (scored.isEmpty()) {
            return new RecoReferencePostsResponseDto(List.of());
        }

        // 좋아요 수는 동점일 때만 쓴다 (유사도가 같으면 반응이 많은 작품을 먼저)
        List<Integer> postIds = scored.stream().map(s -> s.candidate().postId()).toList();
        Map<Integer, Long> likes = new HashMap<>();
        for (Object[] row : referencePostRepository.countLikes(postIds)) {
            likes.put((Integer) row[0], (Long) row[1]);
        }
        Map<Integer, String> themeNames = themeRepository.findAll().stream()
            .collect(Collectors.toMap(Theme::getId, Theme::getName));

        List<RecoReferencePostDto> result = scored.stream()
            .sorted(Comparator
                .comparingDouble(Scored::score).reversed()
                .thenComparing((Scored s) -> likes.getOrDefault(s.candidate().postId(), 0L), Comparator.reverseOrder())
                .thenComparing((Scored s) -> s.candidate().postId(), Comparator.reverseOrder()))
            .limit(LIMIT)
            .map(s -> new RecoReferencePostDto(
                s.candidate().postId(),
                s.candidate().imageUrl(),
                imageThemes.getOrDefault(s.candidate().postImageId(), Set.of()).stream()
                    .sorted().map(themeNames::get).filter(name -> name != null).toList(),
                reason(s),
                caption(s.candidate().content()),
                likes.getOrDefault(s.candidate().postId(), 0L)))
            .toList();
        return new RecoReferencePostsResponseDto(result);
    }

    // 조합의 색상 비율(문구 4개 평균, 합 1)과 테마 목록
    private Profile profileOf(Integer userId, List<Integer> userProductIds) {
        List<UserProductItemResponseDto> items = itemQueryRepository.findByUserIdAndIds(userId, userProductIds);
        List<Integer> productIds = items.stream().map(UserProductItemResponseDto::productId).distinct().toList();

        Map<Integer, Map<Integer, Double>> colorsByProduct = new HashMap<>();
        for (ProductColor pc : productColorRepository.findAllByProductIdIn(productIds)) {
            colorsByProduct.computeIfAbsent(pc.getProductId(), id -> new HashMap<>())
                .merge(pc.getColorId(), pc.getColorRatio().doubleValue(), Double::sum);
        }
        Map<Integer, Set<Integer>> themesByProduct = new HashMap<>();
        for (ProductTheme pt : productThemeRepository.findAllByProductIdIn(productIds)) {
            themesByProduct.computeIfAbsent(pt.getProductId(), id -> new HashSet<>()).add(pt.getThemeId());
        }

        Map<Integer, Double> colors = new HashMap<>();
        Set<Integer> themes = new HashSet<>();
        for (UserProductItemResponseDto item : items) {
            colorsByProduct.getOrDefault(item.productId(), Map.of()).forEach((id, ratio) -> colors.merge(id, ratio, Double::sum));
            themes.addAll(themesByProduct.getOrDefault(item.productId(), Set.of()));
        }
        double total = colors.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total > 0) {
            colors.replaceAll((id, ratio) -> ratio / total);
        }
        return new Profile(colors, themes);
    }

    // 색상 유사도: 같은 색의 비율 중 작은 쪽을 더한다 (0~1). 작품 쪽 비율 합이 1을 넘으면 1로 맞춘다
    static double colorSimilarity(Map<Integer, Double> combo, Map<Integer, Double> image) {
        double imageTotal = image.values().stream().mapToDouble(Double::doubleValue).sum();
        if (imageTotal <= 0 || combo.isEmpty()) {
            return 0;
        }
        double sum = 0;
        for (Map.Entry<Integer, Double> e : image.entrySet()) {
            sum += Math.min(combo.getOrDefault(e.getKey(), 0.0), e.getValue() / Math.max(imageTotal, 1.0));
        }
        return Math.min(1.0, sum);
    }

    // 테마 일치율: 작품의 테마 중 조합 문구들이 가진 테마의 비율 (0~1)
    static double themeMatch(Set<Integer> combo, Set<Integer> image) {
        if (image.isEmpty() || combo.isEmpty()) {
            return 0;
        }
        long matched = image.stream().filter(combo::contains).count();
        return (double) matched / image.size();
    }

    private String reason(Scored s) {
        boolean color = s.color() >= 0.3;
        boolean theme = s.theme() > 0;
        if (color && theme) {
            return "색상과 테마가 유사함";
        }
        return theme ? "테마가 유사함" : "색상이 유사함";
    }

    private String caption(String content) {
        if (content == null) {
            return "";
        }
        String line = content.strip().split("\\R", 2)[0];
        return line.length() > CAPTION_LENGTH ? line.substring(0, CAPTION_LENGTH) + "…" : line;
    }

    private record Profile(Map<Integer, Double> colors, Set<Integer> themes) {
    }

    private record Scored(ReferenceCandidate candidate, double color, double theme, double score) {
    }
}
