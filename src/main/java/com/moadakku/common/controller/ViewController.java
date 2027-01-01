package com.moadakku.common.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.dto.PostSummaryDto;
import com.moadakku.post.service.PostService;
import com.moadakku.tag.enums.TagType;
import com.moadakku.tag.service.TagService;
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
    private final TagService tagService;

    @GetMapping("/")
    public String home(@RequestParam(name = "page", defaultValue = "0") int page,
                       @RequestParam(name = "tab", defaultValue = "all") String tab,
                       @RequestParam(name = "keyword", required = false) String keyword,
                       @RequestParam(name = "colorId", required = false) Integer colorId,
                       @RequestParam(name = "themeId", required = false) Integer themeId,
                       Authentication authentication,
                       Model model) {
        Integer userId = null;
        if (authentication != null && authentication.isAuthenticated()
            && authentication.getPrincipal() instanceof UserPrincipal principal) {
            userId = principal.getUserId();
        }
        boolean following = "following".equals(tab);
        Page<PostSummaryDto> posts = following
            ? postService.getFollowingPostSummaries(userId, page, keyword, colorId, themeId)
            : postService.getPostSummaries(page, userId, keyword, colorId, themeId);
        model.addAttribute("posts", posts);
        model.addAttribute("tab", following ? "following" : "all");
        // 검색창과 필터에 지금 조건을 그대로 보여 주고, 페이지 이동 링크에도 이어 붙인다
        model.addAttribute("keyword", keyword == null ? "" : keyword.strip());
        model.addAttribute("colorId", colorId);
        model.addAttribute("themeId", themeId);
        model.addAttribute("colors", tagService.getTags(TagType.COLOR));
        model.addAttribute("themes", tagService.getTags(TagType.THEME));
        return "home";
    }


    private String comingSoon(Model model, String menuName) {
        model.addAttribute("menuName", menuName);
        return "coming-soon";
    }
}
