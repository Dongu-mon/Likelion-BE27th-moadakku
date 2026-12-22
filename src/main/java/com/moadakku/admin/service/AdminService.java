
package com.moadakku.admin.service;


import com.moadakku.admin.dto.AdminDashboardResponse;
import com.moadakku.admin.dto.AdminUserResponse;
import com.moadakku.post.service.PostService;
import com.moadakku.user.service.UserService;
import com.moadakku.user.enums.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;

import org.springframework.util.StringUtils;

import java.time.LocalDate;


@Service
@RequiredArgsConstructor
public class AdminService{

    private final UserService userService;
    private final PostService postService;

    public AdminDashboardResponse getDashboard() {
        long totalUsers = userService.countUsersExcludingWithdrawn();
        long todaySignups = userService.countSignupsSince(LocalDate.now().atStartOfDay());
        long totalPosts = postService.countPosts();
        long activeSubscribers = 0; // TODO: 구독 기능 구현 후 연결 (2차)

        return new AdminDashboardResponse(totalUsers, todaySignups, totalPosts, activeSubscribers);
    }
    public Page<AdminUserResponse> getUsers(String keyword, String status, int page, int size) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "createdAt")   // 최근 가입 순
        );

        return userService
            .searchUsers(normalizeKeyword(keyword), parseStatus(status), pageable)
            .map(AdminUserResponse::from);   // Page<User> → Page<AdminUserResponse>
    }

    // 검색 키워드 - 공백만 있거나 빈 값이면 null, 검색 조건에서 제외
    private String normalizeKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.trim() : null;
    }

    // 회원 상태 - enum. 비었거나 잘못된 값이면 null(전체)
    private UserStatus parseStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        try {
            return UserStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }



}
