package com.moadakku.reco.dto;

// 조합 추천 이용 조건. 다이어리/노트를 뺀 보유 중 문구가 minOwned개 이상이어야 한다
public record RecoEligibilityDto(int ownedCount, int minOwned) {

    public boolean eligible() {
        return ownedCount >= minOwned;
    }
}
