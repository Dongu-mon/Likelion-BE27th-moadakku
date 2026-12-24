package com.moadakku.notification.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.notification.service.NotificationTargetService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 알림함 화면. 목록은 notification-list.js가 API로 불러온다
@Controller
@RequestMapping("/me/notifications")
public class NotificationViewController {

    private final NotificationTargetService notificationTargetService;

    public NotificationViewController(NotificationTargetService notificationTargetService) {
        this.notificationTargetService = notificationTargetService;
    }

    @GetMapping
    public String notifications() {
        return "notification/list";
    }

    // 알림을 누르면 작품·프로필 등 해당 화면으로 보낸다. 지워졌으면 알림함에서 안내한다
    @GetMapping("/{notificationId}/target")
    public String target(@PathVariable("notificationId") Integer notificationId,
                         @AuthenticationPrincipal UserPrincipal user,
                         RedirectAttributes redirectAttributes) {
        return notificationTargetService.findTargetPath(notificationId, user.getUserId())
            .map(path -> "redirect:" + path)
            .orElseGet(() -> {
                redirectAttributes.addFlashAttribute("targetMissing", true);
                return "redirect:/me/notifications";
            });
    }
}
