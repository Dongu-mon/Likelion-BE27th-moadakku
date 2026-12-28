package com.moadakku.reco.support;

import com.moadakku.product.enums.ProductCategory;
import com.moadakku.reco.support.RecoScorer.Preference;
import com.moadakku.reco.support.RecoScorer.Tags;
import com.moadakku.reco.support.RecoScorer.Weights;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// DB 없이 점수 계산만 확인한다 (스프링을 띄우지 않아 빠르다)
class RecoScorerTest {

    private static final double DELTA = 1e-9;
    private static final Weights WEIGHTS = new Weights(0.5, 0.3, 0.2);

    private static Tags tags(Map<Integer, Double> colors, Set<Integer> themes, RecoGroup group) {
        return new Tags(colors, themes, group);
    }

    @Nested
    @DisplayName("색상 유사도")
    class ColorSimilarity {

        @Test
        @DisplayName("같은 색의 비율 중 작은 쪽을 더한다")
        void sumsMinimumOfSharedColors() {
            Tags a = tags(Map.of(1, 0.6, 2, 0.4), Set.of(), RecoGroup.STICKER);
            Tags b = tags(Map.of(1, 0.3, 3, 0.7), Set.of(), RecoGroup.MEMO);

            assertEquals(0.3, RecoScorer.colorSimilarity(a, b), DELTA);
        }

        @Test
        @DisplayName("겹치는 색이 없으면 0")
        void noSharedColorIsZero() {
            Tags a = tags(Map.of(1, 1.0), Set.of(), RecoGroup.STICKER);
            Tags b = tags(Map.of(2, 1.0), Set.of(), RecoGroup.STICKER);

            assertEquals(0.0, RecoScorer.colorSimilarity(a, b), DELTA);
        }

        @Test
        @DisplayName("완전히 같은 색 구성이면 1")
        void sameColorsIsOne() {
            Tags a = tags(Map.of(1, 0.5, 2, 0.5), Set.of(), RecoGroup.STICKER);

            assertEquals(1.0, RecoScorer.colorSimilarity(a, a), DELTA);
        }

        @Test
        @DisplayName("합이 1을 넘어도 1로 맞춘다")
        void cappedAtOne() {
            Tags a = tags(Map.of(1, 1.0, 2, 1.0), Set.of(), RecoGroup.STICKER);

            assertEquals(1.0, RecoScorer.colorSimilarity(a, a), DELTA);
        }
    }

    @Nested
    @DisplayName("테마 유사도")
    class ThemeSimilarity {

        @Test
        @DisplayName("자카드: 공통 1개 / 전체 3개")
        void jaccard() {
            Tags a = tags(Map.of(), Set.of(1, 2), RecoGroup.STICKER);
            Tags b = tags(Map.of(), Set.of(2, 3), RecoGroup.STICKER);

            assertEquals(1.0 / 3.0, RecoScorer.themeSimilarity(a, b), DELTA);
        }

        @Test
        @DisplayName("한쪽이 비어 있으면 0")
        void emptyIsZero() {
            Tags a = tags(Map.of(), Set.of(), RecoGroup.STICKER);
            Tags b = tags(Map.of(), Set.of(1), RecoGroup.STICKER);

            assertEquals(0.0, RecoScorer.themeSimilarity(a, b), DELTA);
            assertEquals(0.0, RecoScorer.themeSimilarity(b, a), DELTA);
        }
    }

    @Nested
    @DisplayName("종류 다양성")
    class Variety {

        @Test
        @DisplayName("4개가 모두 다른 분류면 1")
        void allDifferent() {
            Tags base = tags(Map.of(), Set.of(), RecoGroup.STICKER);
            List<Tags> picks = List.of(
                tags(Map.of(), Set.of(), RecoGroup.MASKING_TAPE),
                tags(Map.of(), Set.of(), RecoGroup.MEMO),
                tags(Map.of(), Set.of(), RecoGroup.ETC));

            assertEquals(1.0, RecoScorer.variety(base, picks), DELTA);
        }

        @Test
        @DisplayName("4개가 모두 같은 분류면 0.25")
        void allSame() {
            Tags base = tags(Map.of(), Set.of(), RecoGroup.STICKER);
            List<Tags> picks = List.of(base, base, base);

            assertEquals(0.25, RecoScorer.variety(base, picks), DELTA);
        }

        @Test
        @DisplayName("분류 3가지면 0.75")
        void threeGroups() {
            Tags base = tags(Map.of(), Set.of(), RecoGroup.STICKER);
            List<Tags> picks = List.of(
                tags(Map.of(), Set.of(), RecoGroup.STICKER),
                tags(Map.of(), Set.of(), RecoGroup.MEMO),
                tags(Map.of(), Set.of(), RecoGroup.ETC));

            assertEquals(0.75, RecoScorer.variety(base, picks), DELTA);
        }
    }

    @Nested
    @DisplayName("조합 점수")
    class Score {

        @Test
        @DisplayName("색·테마가 같고 분류가 모두 다르면 만점(1.0)")
        void perfectScore() {
            Map<Integer, Double> colors = Map.of(1, 0.5, 2, 0.5);
            Set<Integer> themes = Set.of(1);
            Tags base = tags(colors, themes, RecoGroup.STICKER);
            List<Tags> picks = List.of(
                tags(colors, themes, RecoGroup.MASKING_TAPE),
                tags(colors, themes, RecoGroup.MEMO),
                tags(colors, themes, RecoGroup.ETC));

            assertEquals(1.0, RecoScorer.score(base, picks, null, WEIGHTS), DELTA);
        }

        @Test
        @DisplayName("선호 색상은 색상 점수의 절반(0.5 : 0.5)으로 섞인다")
        void preferredColorIsBlended() {
            Tags base = tags(Map.of(1, 1.0), Set.of(), RecoGroup.STICKER);
            List<Tags> picks = List.of(
                tags(Map.of(2, 1.0), Set.of(), RecoGroup.MEMO),
                tags(Map.of(3, 1.0), Set.of(), RecoGroup.MEMO));
            Preference preference = new Preference(2, null);

            // 색상: 0.5*0 + 0.5*(선호 색 가진 추천 1/2) = 0.25 → 0.5*0.25
            // 다양성: 분류 2종 / 3개 = 2/3 → 0.2*(2/3)
            double expected = 0.5 * 0.25 + 0.2 * (2.0 / 3.0);

            assertEquals(expected, RecoScorer.score(base, picks, preference, WEIGHTS), DELTA);
        }

        @Test
        @DisplayName("선호 정보가 없으면(null) 선호 보정 없이 계산한다")
        void nullPreference() {
            Tags base = tags(Map.of(1, 1.0), Set.of(1), RecoGroup.STICKER);
            List<Tags> picks = List.of(tags(Map.of(1, 1.0), Set.of(1), RecoGroup.MEMO));

            // 색상 1, 테마 1, 다양성 2/2=1
            assertEquals(1.0, RecoScorer.score(base, picks, null, WEIGHTS), DELTA);
        }
    }

    @Nested
    @DisplayName("선호 일치 확인")
    class PreferenceChecks {

        private final Tags tags = tags(Map.of(5, 1.0), Set.of(7), RecoGroup.STICKER);

        @Test
        void matchesPreferredColorAndTheme() {
            Preference preference = new Preference(5, 7);

            assertTrue(RecoScorer.hasPreferredColor(tags, preference));
            assertTrue(RecoScorer.hasPreferredTheme(tags, preference));
        }

        @Test
        void nullPreferenceNeverMatches() {
            assertFalse(RecoScorer.hasPreferredColor(tags, null));
            assertFalse(RecoScorer.hasPreferredTheme(tags, null));
            assertFalse(RecoScorer.hasPreferredColor(tags, new Preference(null, null)));
        }

        @Test
        void candidateAffinityAddsPreferenceBonus() {
            Tags base = tags(Map.of(5, 1.0), Set.of(7), RecoGroup.MEMO);

            // 색상 1 + 테마 1 + 선호 색 0.5 + 선호 테마 0.5
            assertEquals(3.0, RecoScorer.candidateAffinity(base, tags, new Preference(5, 7)), DELTA);
            assertEquals(2.0, RecoScorer.candidateAffinity(base, tags, null), DELTA);
        }
    }

    @Nested
    @DisplayName("추천 분류(RecoGroup)")
    class Group {

        @Test
        void mapsCategoriesToGroups() {
            assertEquals(RecoGroup.STICKER, RecoGroup.of(ProductCategory.KISSCUT));
            assertEquals(RecoGroup.STICKER, RecoGroup.of(ProductCategory.SEAL_STICKER));
            assertEquals(RecoGroup.MASKING_TAPE, RecoGroup.of(ProductCategory.MASKING_TAPE));
            assertEquals(RecoGroup.MEMO, RecoGroup.of(ProductCategory.POSTCARD));
            assertEquals(RecoGroup.ETC, RecoGroup.of(ProductCategory.STAMP));
        }

        @Test
        void diaryNoteIsNotRecommendable() {
            assertNull(RecoGroup.of(ProductCategory.DIARY_NOTE));
            assertFalse(RecoGroup.isRecommendable(ProductCategory.DIARY_NOTE));
            assertTrue(RecoGroup.isRecommendable(ProductCategory.STICKER));
        }
    }
}
