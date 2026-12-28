package com.moadakku.reco.entity;

// 추천 세션의 종류
public enum RecoType {
    COMBINATION,    // 회원이 기준 문구를 골라 받은 조합 추천
    SLEEP           // 주간 잠자는 문구 추천에서 만든 활용 조합 (추천 횟수를 줄이지 않는다)
}
