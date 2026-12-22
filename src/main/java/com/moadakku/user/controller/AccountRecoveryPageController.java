package com.moadakku.user.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AccountRecoveryPageController {

    // 아이디 찾기 화면
    @GetMapping("/auth/find-id")
    public String findIdPage() {
        return "user/find-id";
    }

    // 비밀번호 재설정
    @GetMapping("/auth/password-reset")
    public String passwordResetPage() {
        return "user/password-reset";
    }
}
