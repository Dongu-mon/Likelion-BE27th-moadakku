package com.moadakku.sns.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
@Getter @Setter
public class FollowResponseDto {

    private Integer userId;
    private boolean following;
    private long followerCount;
}
