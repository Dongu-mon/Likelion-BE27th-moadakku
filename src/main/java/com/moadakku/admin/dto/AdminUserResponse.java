package com.moadakku.admin.dto;

import com.moadakku.user.entity.User;

import java.time.LocalDateTime;

public record AdminUserResponse(
    Integer userId,
    String nickname,
    String loginId,
    String status,
    String role,
    LocalDateTime createdAt

){
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(
            user.getId(),
            user.getNickname(),
            user.getLoginId(),
            user.getStatus().name(),
            user.getRole().name(),
            user.getCreatedAt()
        );
    }
}

