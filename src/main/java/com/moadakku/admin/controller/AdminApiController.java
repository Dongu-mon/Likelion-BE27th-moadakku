package com.moadakku.admin.controller;

import com.moadakku.admin.dto.AdminUserStatusRequest;
import com.moadakku.admin.dto.AdminUserStatusResponse;
import com.moadakku.admin.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminApiController {
    private final AdminService adminService;

    // 회원 상태 변경
    @PatchMapping("/users/{userId}/status")
    public AdminUserStatusResponse changeUserStatus(@PathVariable Integer userId,
                                                    @RequestBody AdminUserStatusRequest request) {
        return adminService.changeUserStatus(userId, request.status());
    }

}
