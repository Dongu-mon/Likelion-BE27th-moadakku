package com.moadakku.user.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

    // 로그인 화면 조회
    @GetMapping("/auth/login")
    public String loginPage(
            @RequestParam(value = "error", required = false) String error,
            Model model) {

        if (error != null) {
            model.addAttribute(
                "errorMessage",
                "kakao_email_exists".equals(error)
                    ? "이미 가입된 이메일입니다. 기존 계정으로 로그인한 뒤 마이페이지에서 카카오 계정을 연결해 주세요."
                    : "아이디 또는 비밀번호를 확인해주세요."
            );
        }

        return "user/login";
    }
}