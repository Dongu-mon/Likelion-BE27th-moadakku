package com.moadakku.admin.dto;

// 응답: {"userId": 12, "status": "SUSPENDED"}
public record AdminUserStatusResponse(Integer userId, String status) {

}
