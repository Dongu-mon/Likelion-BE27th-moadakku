package com.moadakku.product.enums;

import lombok.Getter;

@Getter
public enum ProductSource {
    TWENTY("트웬티"),     // 트웬티 크롤링 (https://twenty.style)
    TENBYTEN("텐바이텐"), // 텐바이텐 크롤링 (https://www.10x10.co.kr)
    ADMIN("관리자"),      // 크롤링에 없는 문구를 관리자가 직접 등록
    USER("회원");         // 회원이 직접 등록. 모든 회원에게 공개된다

    private final String displayName; // 관리자 목록의 출처 표시

    ProductSource(String displayName) {
        this.displayName = displayName;
    }
}
