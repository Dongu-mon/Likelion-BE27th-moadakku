package com.moadakku.reco.support;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

// 조합 점수 계산. DB를 쓰지 않는 순수 계산이라 단독으로 시험할 수 있다
// 점수 = 색상 조화 x 색상 가중치 + 테마 유사도 x 테마 가중치 + 종류 다양성 x 다양성 가중치 (기본 0.5 / 0.3 / 0.2)
// 색상·테마는 "기준 문구와 추천 문구"를 비교한다
public final class RecoScorer {

    // 문구 하나의 태그. colors는 색상 id와 비율(0~1), themes는 테마 id
    public record Tags(Map<Integer, Double> colors, Set<Integer> themes, RecoGroup group) {
    }

    // 회원의 선호 색상·테마. 없으면 null
    public record Preference(Integer colorId, Integer themeId) {
    }

    public record Weights(double color, double theme, double variety) {
    }

    private RecoScorer() {
    }

    // 두 문구의 색이 얼마나 겹치는지. 공통 색의 비율 중 작은 쪽을 더한다 (0~1)
    public static double colorSimilarity(Tags a, Tags b) {
        double sum = 0;
        for (Map.Entry<Integer, Double> entry : a.colors().entrySet()) {
            Double other = b.colors().get(entry.getKey());
            if (other != null) {
                sum += Math.min(entry.getValue(), other);
            }
        }
        return Math.min(1.0, sum);
    }

    // 두 문구의 테마가 얼마나 겹치는지 (자카드 유사도, 0~1)
    public static double themeSimilarity(Tags a, Tags b) {
        if (a.themes().isEmpty() || b.themes().isEmpty()) {
            return 0;
        }
        Set<Integer> common = new HashSet<>(a.themes());
        common.retainAll(b.themes());
        Set<Integer> all = new HashSet<>(a.themes());
        all.addAll(b.themes());
        return (double) common.size() / all.size();
    }

    // 후보를 미리 줄일 때 쓰는 값: 기준 문구와의 어울림 + 선호 일치 (0~3)
    public static double candidateAffinity(Tags base, Tags candidate, Preference preference) {
        double affinity = colorSimilarity(base, candidate) + themeSimilarity(base, candidate);
        if (preference != null) {
            affinity += 0.5 * flag(hasPreferredColor(candidate, preference)) + 0.5 * flag(hasPreferredTheme(candidate, preference));
        }
        return affinity;
    }

    // 조합 전체 점수 (감점 전, 0~1). picks는 기준 문구를 뺀 추천 문구들
    public static double score(Tags base, List<Tags> picks, Preference preference, Weights weights) {
        double colorHarmony = picks.stream().mapToDouble(p -> colorSimilarity(base, p)).average().orElse(0);
        double themeHarmony = picks.stream().mapToDouble(p -> themeSimilarity(base, p)).average().orElse(0);

        // 선호 색상·테마는 같은 비중(0.5 : 0.5)으로, 각자 색상·테마 점수 안에서 절반을 차지한다
        double colorScore = colorHarmony;
        double themeScore = themeHarmony;
        if (preference != null && preference.colorId() != null) {
            colorScore = 0.5 * colorHarmony + 0.5 * share(picks, t -> hasPreferredColor(t, preference));
        }
        if (preference != null && preference.themeId() != null) {
            themeScore = 0.5 * themeHarmony + 0.5 * share(picks, t -> hasPreferredTheme(t, preference));
        }
        return weights.color() * colorScore + weights.theme() * themeScore + weights.variety() * variety(base, picks);
    }

    // 서로 다른 추천 분류 수 ÷ 문구 수 (기준 문구 포함)
    public static double variety(Tags base, List<Tags> picks) {
        Set<RecoGroup> groups = new HashSet<>();
        groups.add(base.group());
        picks.forEach(p -> groups.add(p.group()));
        return (double) groups.size() / (picks.size() + 1);
    }

    public static boolean hasPreferredColor(Tags tags, Preference preference) {
        return preference != null && preference.colorId() != null && tags.colors().containsKey(preference.colorId());
    }

    public static boolean hasPreferredTheme(Tags tags, Preference preference) {
        return preference != null && preference.themeId() != null && tags.themes().contains(preference.themeId());
    }

    private static double share(List<Tags> items, Predicate<Tags> test) {
        return items.isEmpty() ? 0 : (double) items.stream().filter(test).count() / items.size();
    }

    private static double flag(boolean value) {
        return value ? 1 : 0;
    }
}
