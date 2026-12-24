package com.moadakku.chat.dto;

import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;

public record ChatMemberResponseDto(Integer userId, String nickname) {

    // 탈퇴한 회원은 닉네임을 숨긴다
    public static ChatMemberResponseDto from(User user) {
        String nickname = user.getStatus() == UserStatus.WITHDRAWN ? "탈퇴한 회원" : user.getNickname();
        return new ChatMemberResponseDto(user.getId(), nickname);
    }
}
