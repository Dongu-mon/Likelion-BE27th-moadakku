package com.moadakku.common.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.dto.PostSummaryDto;
import com.moadakku.post.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

// 공통 화면
@Controller
@RequiredArgsConstructor
public class ViewController {

    private final PostService postService;

    @GetMapping("/")
    public String home(@RequestParam(name = "page", defaultValue = "0") int page,
                       @RequestParam(name = "tab", defaultValue = "all") String tab,
                       Authentication authentication,
                       Model model) {
        Integer userId = null;
        if (authentication != null && authentication.isAuthenticated()
            && authentication.getPrincipal() instanceof UserPrincipal principal) {
            userId = principal.getUserId();
        }
        boolean following = "following".equals(tab);
        Page<PostSummaryDto> posts = following
            ? postService.getFollowingPostSummaries(userId, page)
            : postService.getPostSummaries(page, userId);
        model.addAttribute("posts", posts);
        model.addAttribute("tab", following ? "following" : "all");
        return "home";
    }

    // 준비 중 화면. 기능을 만들면 해당 도메인으로 옮긴다
    @GetMapping("/me/product")
    public String product(Model model) {
        return comingSoon(model, "내 문구함");
    }

    @GetMapping("/recommend")
    public String recommend(Model model) {
        return comingSoon(model, "조합 추천");
    }

    @GetMapping("/plus")
    public String plus(Model model) {
        return comingSoon(model, "모꾸 플러스");
    }

    private String comingSoon(Model model, String menuName) {
        model.addAttribute("menuName", menuName);
        return "coming-soon";
    }
}
