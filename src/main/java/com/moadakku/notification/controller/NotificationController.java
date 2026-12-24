package com.moadakku.notification.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.notification.dto.NotificationPageResponseDto;
import com.moadakku.notification.dto.NotificationReadResponseDto;
import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.enums.NotificationCategory;
import com.moadakku.notification.service.NotificationService;
import com.moadakku.notification.support.SsePublisher;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;


@RestController
@RequestMapping("/api/me/notifications")
public class NotificationController {

    // 한 페이지 기본 20개, 한 번에 너무 많이 가져오지 않도록 최대 100개로 제한한다
    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationService notificationService;
    private final SsePublisher ssePublisher;

    public NotificationController(NotificationService notificationService, SsePublisher ssePublisher) {
        this.notificationService = notificationService;
        this.ssePublisher = ssePublisher;
    }

    // 내 알림 목록. 최신순, size를 안 보내면 20개. category는 알림함 탭(ACTIVITY, SUBSCRIPTION, WEEKLY)
    @GetMapping
    public ResponseEntity<NotificationPageResponseDto> getNotifications(
        @RequestParam(value = "category", required = false) NotificationCategory category,
        @RequestParam(value = "unreadOnly", defaultValue = "false") boolean unreadOnly,
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "size", defaultValue = "20") int size,
        @AuthenticationPrincipal UserPrincipal user
    ) {

        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "page는 0 이상, size는 1~" + MAX_PAGE_SIZE + " 사이로 입력하세요.");
        }
        Integer userId = user.getUserId();
        Page<Notification> notifications = notificationService.getNotifications(userId, category, unreadOnly, page, size);
        long unreadCount = notificationService.countUnread(userId);
        return ResponseEntity.ok(NotificationPageResponseDto.from(notifications, unreadCount));
    }

    // 실시간 알림 연결. 응답을 끝내지 않고 열어 둔 채 새 알림이 생길 때마다 보낸다
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal UserPrincipal user) {
        return ssePublisher.connect(user.getUserId());
    }

    // 알림 한 건 읽음 처리, 남의 알림이면 서비스에서 404
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationReadResponseDto> markAsRead(
        @PathVariable("notificationId") Integer notificationId,
        @AuthenticationPrincipal UserPrincipal user
    ) {
        notificationService.markAsRead(notificationId, user.getUserId());
        return ResponseEntity.ok(new NotificationReadResponseDto(notificationId, true));
    }

    // 모두 읽음 처리 , API 명세서에 아직 없는 API라 추가 반영 필요
    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(
        @AuthenticationPrincipal UserPrincipal user
    ) {
        notificationService.markAllAsRead(user.getUserId());
        return ResponseEntity.noContent().build();
    }
}
