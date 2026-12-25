package com.moadakku.profile.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.dto.PostSummaryDto;
import com.moadakku.post.service.PostService;
import com.moadakku.profile.dto.ProfileDto;
import com.moadakku.profile.service.ProfileService;
import org.springframework.data.domain.Page;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ProfileController {

    private final ProfileService profileService;
    private final PostService postService;

    public ProfileController(ProfileService profileService, PostService postService) {
        this.profileService = profileService;
        this.postService = postService;
    }

    // 작품 카드의 회원 아이콘을 누르면 이동하는 프로필 화면
    @GetMapping("/profile/{userId}")
    public String profile(@PathVariable Integer userId,
                          @RequestParam(name = "page", defaultValue = "0") int page,
                          Authentication authentication,
                          Model model) {
        Integer viewerId = findUserId(authentication);

        // 프로필을 먼저 조회해서 없는 회원이면 여기서 404 로 끝낸다
        ProfileDto profile = profileService.getProfile(userId, viewerId);
        Page<PostSummaryDto> posts = profile.hidden()
            ? Page.empty()
            : postService.getUserProfileSummaries(userId, viewerId, page);

        model.addAttribute("profile", profile);
        model.addAttribute("posts", posts);
        return "profile/profile";
    }

    private Integer findUserId(Authentication authentication) {
        if (authentication != null
            && authentication.isAuthenticated()
            && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getUserId();
        }
        return null;
    }
}
