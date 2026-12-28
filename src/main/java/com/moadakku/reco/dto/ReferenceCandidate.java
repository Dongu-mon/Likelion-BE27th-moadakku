package com.moadakku.reco.dto;

// 참고 작품 후보: 작품의 대표 사진(sort_order 0)과 설명
public record ReferenceCandidate(Integer postImageId, Integer postId, String imageUrl, String content) {
}
