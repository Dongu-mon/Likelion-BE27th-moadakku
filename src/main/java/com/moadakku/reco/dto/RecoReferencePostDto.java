package com.moadakku.reco.dto;

import java.util.List;

// 참고 작품 한 개. 점수는 내보내지 않는다 (명세: referencePosts[]: postId, imageUrl, tags, reasonSummary)
// caption(작품 설명 앞부분)과 likeCount는 화면용으로 덧붙였다
public record RecoReferencePostDto(
    Integer postId,
    String imageUrl,
    List<String> tags,
    String reasonSummary,
    String caption,
    long likeCount
) {
}
