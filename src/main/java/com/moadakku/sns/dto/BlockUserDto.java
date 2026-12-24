package com.moadakku.sns.dto;

import com.moadakku.user.entity.User;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BlockUserDto {

    private Integer userId;
    private String nickname;
    private String imageUrl;


    public BlockUserDto(Integer userId, String nickname, String imageUrl) {
        this.userId = userId;
        this.nickname = nickname;
        this.imageUrl = imageUrl;
    }

    public static BlockUserDto from(User user) {
        return new BlockUserDto(user.getId(), user.getNickname(), user.getProfileImageUrl());
    }
}
