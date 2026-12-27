package com.moadakku.reco.dto;

// POST /api/me/recommendations/combinations 요청
// requestKey: 같은 요청을 다시 보냈을 때 한 번만 처리하게 하는 식별값 (선택)
public record RecoCombinationRequestDto(Integer baseItemId, String requestKey) {
}
