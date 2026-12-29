package com.moadakku.chat.dto;

import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;

public record ChatMemberResponseDto(Integer userId, String nickname, String profileImageUrl) {

    // 탈퇴한 회원은 닉네임과 프로필 사진을 숨긴다
    public static ChatMemberResponseDto from(User user) {
        if (user.getStatus() == UserStatus.WITHDRAWN) {
            return new ChatMemberResponseDto(user.getId(), "탈퇴한 회원", null);
        }
        return new ChatMemberResponseDto(user.getId(), user.getNickname(), user.getProfileImageUrl());
    }
}
