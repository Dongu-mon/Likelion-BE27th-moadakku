package com.moadakku.product.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ProductCategory {
    STICKER("스티커"),
    SEAL_STICKER("씰스티커"),
    KISSCUT("키스컷"),
    MASKING_TAPE("마스킹테이프"),
    MEMO("메모지/떡메"),
    DIARY_NOTE("다이어리/노트"),
    PAPER("모조지"),
    STAMP("스탬프"),
    POSTCARD("엽서/카드"),
    ETC("기타");

    private final String displayName;
}
