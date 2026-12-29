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
                switch (error) {
                    case "kakao_email_exists" ->
                        "이미 가입된 이메일입니다. 기존 계정으로 로그인한 뒤 마이페이지에서 카카오 계정을 연결해 주세요.";
                    case "kakao" -> "카카오 로그인에 실패했어요. 잠시 뒤 다시 시도해 주세요.";
                    default -> "아이디 또는 비밀번호를 확인해주세요.";
                }
            );
        }

        return "user/login";
    }
}