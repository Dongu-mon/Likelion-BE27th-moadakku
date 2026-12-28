package com.moadakku.reco.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// 조합 추천 설정. application.yml에 moadakku.reco.* 로 바꿀 수 있고, 없으면 기능 정의서의 기본값을 쓴다
@ConfigurationProperties(prefix = "moadakku.reco")
public record RecoProperties(
    @DefaultValue("10") int minOwned,            // 조합 추천에 필요한 보유 문구 수 (다이어리/노트 제외)
    @DefaultValue("0.5") double colorWeight,     // 기준 문구와의 색상 조화
    @DefaultValue("0.3") double themeWeight,     // 테마 유사도
    @DefaultValue("0.2") double varietyWeight,   // 문구 종류 다양성
    @DefaultValue("0.1") double recentPenalty,   // 최근 추천된 문구 하나당 감점
    @DefaultValue("7") int recentDays,           // 최근으로 보는 기간(일)
    @DefaultValue("true") boolean limitEnabled,  // 무료 회원의 하루 추천 횟수 제한 사용 (개발 중에는 false로 끌 수 있다)
    @DefaultValue("1") int freeDailyLimit,       // 무료 회원이 하루에 받을 수 있는 조합 추천 횟수
    @DefaultValue("true") boolean weeklyPlusOnly,         // 주간 잠자는 문구 추천을 플러스 회원만 쓰게 할지 (명세: 플러스 전용. 개발 중에는 false로 끌 수 있다)
    @DefaultValue("true") boolean weeklySchedulerEnabled, // 매일 9시 주간 추천 자동 실행
    @DefaultValue("false") boolean weeklyCreateOnView     // 화면을 열 때 이번 주 추천을 만든다. 기본은 끔: 추천은 스케줄러가 만들고 알림도 그때 간다 (스케줄러 없이 시험할 때만 true)
) {
}
