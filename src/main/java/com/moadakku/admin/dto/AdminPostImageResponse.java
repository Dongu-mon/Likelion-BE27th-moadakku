package com.moadakku.admin.dto;

import com.moadakku.post.entity.PostImage;
import com.moadakku.post.enums.PostStatus;

import java.util.List;

// 관리자 작품 사진 검수 목록의 한 줄 (작품의 대표 사진)
public record AdminPostImageResponse(
    Integer postImageId,
    Integer postId,
    String imageUrl,
    String authorNickname,
    PostStatus postStatus,
    List<String> colors,
    List<String> themes
) {

    public static AdminPostImageResponse from(PostImage image, List<String> colors, List<String> themes) {
        String nickname = image.getPost().getUser() != null ? image.getPost().getUser().getNickname() : "알 수 없음";
        return new AdminPostImageResponse(image.getId(), image.getPost().getId(), image.getImageUrl(), nickname,
            image.getPost().getStatus(), colors, themes);
    }
}
