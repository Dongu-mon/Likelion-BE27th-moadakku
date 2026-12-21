

package com.moadakku.admin.service;


import com.moadakku.admin.dto.AdminDashboardResponse;
import com.moadakku.admin.dto.AdminUserResponse;
import org.springframework.stereotype.Service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminService{

    //TODO: 나중에 실제 값으로 교체, 구현
    public AdminDashboardResponse getDashboard(){
        return new AdminDashboardResponse(0,0,0,0);
    }

    //더미 회원 값
    //TODO: 나중에 실제 값으로 교체, 구현
    private static final List<AdminUserResponse> DUMMY_USERS = List.of(
        new AdminUserResponse(1, "모아", "moa01", "ACTIVE", "USER", LocalDateTime.of(2026, 12, 1, 10, 0)),
        new AdminUserResponse(2, "다꾸", "dakku02", "SUSPENDED", "USER", LocalDateTime.of(2026, 12, 5, 15, 30)),
        new AdminUserResponse(3, "관리자", "admin", "ACTIVE", "ADMIN", LocalDateTime.of(2026, 11, 20, 9, 0))
    );
    public Page<AdminUserResponse> getUsers(String keyword, String status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));

        List<AdminUserResponse> result = DUMMY_USERS.stream()
            .filter(m -> !StringUtils.hasText(keyword)
                || m.nickname().contains(keyword)
                || m.loginId().contains(keyword))
            .filter(m -> !StringUtils.hasText(status) || m.status().equals(status))
            .toList();

        return new PageImpl<>(result, pageable, result.size());
    }






}
