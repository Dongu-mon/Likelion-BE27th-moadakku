package com.moadakku.user.dto;

import com.moadakku.user.entity.User;
import com.moadakku.user.entity.UserPreference;
import com.moadakku.user.enums.SignupType;

public record MyPageResponse(
    String nickname,
    String profileImageUrl,
    String bio,
    SignupType signupType,
    boolean kakaoLinked,
    String colorName,
    String themeName
) {
    public static MyPageResponse of(User user, boolean kakaoLinked, UserPreference preference) {
        return new MyPageResponse(
            user.getNickname(),
            user.getProfileImageUrl(),
            user.getBio(),
            user.getSignupType(),
            kakaoLinked,
            preference == null ? null : preference.getColor().getName(),
            preference == null ? null : preference.getTheme().getName()
        );
    }
}
