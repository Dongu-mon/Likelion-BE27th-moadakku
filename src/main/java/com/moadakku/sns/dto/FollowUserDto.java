package com.moadakku.sns.dto;

import com.moadakku.user.entity.User;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FollowUserDto {

    private Integer userId;
    private String nickname;
    private String imageUrl;
    private boolean following; //팔로우,팔로잉 구별
    private boolean me; // 본인 줄에는 팔로우 버튼을 숨기기 위한 값


    public FollowUserDto(Integer userId, String nickname, String imageUrl) {
        this.userId = userId;
        this.nickname = nickname;
        this.imageUrl = imageUrl;
    }

    public FollowUserDto(Integer userId, String nickname, String imageUrl, boolean following, boolean me) {
        this.userId = userId;
        this.nickname = nickname;
        this.imageUrl = imageUrl;
        this.following = following;
        this.me = me;
    }

    public static FollowUserDto from(User user) {
        return new FollowUserDto(user.getId(), user.getNickname(), user.getProfileImageUrl());
    }
}
