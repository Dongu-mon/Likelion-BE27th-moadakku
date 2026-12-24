package com.moadakku.notification.dto;

import com.moadakku.notification.entity.Notification;
import org.springframework.data.domain.Page;

import java.util.List;

// 내 알림 목록 응답. 페이지 정보와 함께 헤더 숫자에 쓸 읽지 않은 알림 수를 담는다.
public record NotificationPageResponseDto(
    List<NotificationResponseDto> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    long unreadCount
) {
    public static NotificationPageResponseDto from(Page<Notification> page, long unreadCount) {
        return new NotificationPageResponseDto(
            page.getContent().stream().map(NotificationResponseDto::from).toList(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages(),
            unreadCount
        );
    }
}
