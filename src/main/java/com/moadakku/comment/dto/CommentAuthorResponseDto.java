package com.moadakku.comment.dto;

import com.moadakku.user.entity.User;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CommentAuthorResponseDto {
    private final Integer userId;
    private final String nickname;
    private final String profileImageUrl;   // 없으면 null → 기본 아이콘

    public static CommentAuthorResponseDto from(User user){
        return new CommentAuthorResponseDto(user.getId(), user.getNickname(), user.getProfileImageUrl());
    }
}
