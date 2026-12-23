package com.moadakku.sns.controller;

import com.moadakku.sns.service.SocialService;
import com.moadakku.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PutMapping;

@Controller
@RequiredArgsConstructor
public class SocialController {

    private final SocialService socialService;

    @PutMapping("/users/{userId}/followers/me")
    public String follow(User me, User target) {
        socialService.follow(me.getId(), target.getId());
        return "";
    }
}
