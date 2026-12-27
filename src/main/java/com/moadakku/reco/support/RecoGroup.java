package com.moadakku.reco.support;

import com.moadakku.product.enums.ProductCategory;

// 추천 분류 4개. 문구 종류를 이렇게 묶어서 "종류 다양성"을 계산한다 (FUNC-RECO-003)
// 다이어리/노트는 추천 대상이 아니라서 분류가 없다(null)
public enum RecoGroup {
    STICKER,        // 스티커, 키스컷, 씰스티커
    MASKING_TAPE,   // 마스킹테이프
    MEMO,           // 메모지/떡메, 모조지, 엽서/카드
    ETC;            // 스탬프, 기타

    public static RecoGroup of(ProductCategory category) {
        if (category == null) {
            return ETC;
        }
        return switch (category) {
            case STICKER, KISSCUT, SEAL_STICKER -> STICKER;
            case MASKING_TAPE -> MASKING_TAPE;
            case MEMO, PAPER, POSTCARD -> MEMO;
            case STAMP, ETC -> ETC;
            case DIARY_NOTE -> null;
        };
    }

    // 조합 추천 대상 문구인지 (다이어리/노트는 아니다)
    public static boolean isRecommendable(ProductCategory category) {
        return category != ProductCategory.DIARY_NOTE;
    }
}
