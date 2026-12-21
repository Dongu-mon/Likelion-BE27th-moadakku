package com.moadakku.admin.dto;

import java.time.LocalDateTime;

public record AdminUserResponse(
    Integer userId,
    String nickname,
    String loginId,
    String status,
    String role,
    LocalDateTime createdAt

){
}

