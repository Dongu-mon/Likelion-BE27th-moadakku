package com.moadakku.subscription.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

// 구독 화면
@Controller
public class SubscriptionPageController {

    // 모꾸 플러스 안내
    @GetMapping("/plus")
    public String guide() {
        return "subscription/guide";
    }
}
