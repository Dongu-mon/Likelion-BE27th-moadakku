package com.moadakku.home.controller;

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

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final PostService postService;

    @GetMapping("/")
    public String home(@RequestParam(name = "page", defaultValue = "0") int page,
                       Authentication authentication,
                       Model model) {
        Integer userId = null;
        if (authentication != null && authentication.isAuthenticated()
            && authentication.getPrincipal() instanceof UserPrincipal principal) {
            userId = principal.getUserId();
        }
        Page<PostSummaryDto> posts = postService.getPostSummaries(page, userId);
        model.addAttribute("posts", posts);
        return "home";
    }

}
