package com.moadakku.user.dto;

import com.moadakku.user.entity.User;

// 공통 헤더에 보여줄 내 닉네임과 사진
public record HeaderProfileResponse(String nickname, String profileImageUrl) {

    public static HeaderProfileResponse from(User user) {
        return new HeaderProfileResponse(user.getNickname(), user.getProfileImageUrl());
    }
}
