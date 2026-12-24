package com.moadakku.chat.controller;

import com.moadakku.chat.service.ChatService;
import com.moadakku.common.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

// 채팅 화면
@Controller
@RequestMapping("/chats")
@RequiredArgsConstructor
public class ChatPageController {

    private final ChatService chatService;

    @GetMapping
    public String list() {
        return "chat/list";
    }

    @GetMapping("/{chatId}")
    public String room(@AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable Integer chatId,
                       Model model) {
        model.addAttribute("room", chatService.getRoom(chatId, principal.getUserId()));
        model.addAttribute("loginUserId", principal.getUserId());
        return "chat/room";
    }
}
