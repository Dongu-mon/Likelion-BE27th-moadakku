package com.moadakku.comment.dto;

import com.moadakku.user.entity.User;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CommentAuthorResponseDto {
    private final Integer userId;
    private final String nickname;

    public static CommentAuthorResponseDto from(User user){
        return new CommentAuthorResponseDto(user.getId(), user.getNickname());
    }
}
