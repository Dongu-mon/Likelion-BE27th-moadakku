package com.moadakku.user.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.service.PostService;
import com.moadakku.user.service.MyPageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/users/me")
@RequiredArgsConstructor
public class MyPageController {

    private final MyPageService myPageService;
    private final PostService postService;

    // 마이페이지 화면
    @GetMapping
    public String getMyPage(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(name = "page", defaultValue = "0") int page,
            Model model) {

        // 로그인한 본인의 회원 ID만 사용
        Integer userId = principal.getUserId();
        model.addAttribute("profile", myPageService.getMyPage(userId));
        model.addAttribute("posts", postService.getMyPostSummaries(userId, page));
        return "user/mypage";
    }
}
