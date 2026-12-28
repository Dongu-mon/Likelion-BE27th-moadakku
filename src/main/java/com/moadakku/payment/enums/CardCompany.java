package com.moadakku.payment.enums;

import java.util.Arrays;

// 토스 카드사 코드와 화면에 보여줄 이름
public enum CardCompany {
    IBK_BC("3K", "기업비씨카드"),
    GWANGJU("46", "광주은행카드"),
    LOTTE("71", "롯데카드"),
    KDB("30", "산업은행카드"),
    BC("31", "BC카드"),
    SAMSUNG("51", "삼성카드"),
    SAEMAUL("38", "새마을금고카드"),
    SHINHAN("41", "신한카드"),
    SHINHYEOP("62", "신협카드"),
    CITI("36", "씨티카드"),
    WOORI_BC("33", "우리카드"),
    WOORI("W1", "우리카드"),
    POST("37", "우체국카드"),
    SAVINGBANK("39", "저축은행카드"),
    JEONBUK("35", "전북은행카드"),
    JEJU("42", "제주은행카드"),
    KAKAOBANK("15", "카카오뱅크카드"),
    KBANK("3A", "케이뱅크카드"),
    TOSSBANK("24", "토스뱅크카드"),
    HANA("21", "하나카드"),
    HYUNDAI("61", "현대카드"),
    KOOKMIN("11", "국민카드"),
    NONGHYEOP("91", "농협카드"),
    SUHYEOP("34", "수협카드");

    private final String code;
    private final String label;

    CardCompany(String code, String label) {
        this.code = code;
        this.label = label;
    }

    // 모르는 코드는 "카드"로 표시
    public static String labelOf(String code) {
        return Arrays.stream(values())
            .filter(company -> company.code.equals(code))
            .map(company -> company.label)
            .findFirst()
            .orElse("카드");
    }
}
