package com.moadakku.sns.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.service.PostService;
import com.moadakku.sns.dto.*;
import com.moadakku.sns.exception.BlockedUserException;
import com.moadakku.sns.repository.FollowRepository;
import com.moadakku.sns.service.SocialService;
import com.moadakku.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class SocialController {

    private final SocialService socialService;
    private final FollowRepository followRepository;
    private final PostService postService;

    @PutMapping("/users/{userId}/followers/me")
    @ResponseBody
    public FollowResponseDto follow(@PathVariable Integer userId, Authentication authentication) {
        Integer meId = findUserId(authentication);
        socialService.follow(meId, userId);
        return new FollowResponseDto(userId, true, followRepository.countByFollowingId(userId));
    }

    @DeleteMapping("/users/{userId}/followers/me")
    @ResponseBody
    public FollowResponseDto unFollow(@PathVariable Integer userId, Authentication authentication) {
        Integer meId = findUserId(authentication);
        socialService.unFollow(meId, userId);
        return new FollowResponseDto(userId, false, followRepository.countByFollowingId(userId));
    }

    @GetMapping("/users/{userId}/follows")
    public String followingList(@PathVariable Integer userId,
                                @RequestParam(name = "tab", defaultValue = "followers") String tab,
                                Authentication authentication, Model model) {
        Integer viewerId = findUserId(authentication);
        model.addAttribute("tab","followings".equals(tab) ? "followings" : "followers");
        try {
            model.addAttribute("followers", socialService.getFollowers(userId, viewerId));
            model.addAttribute("followings", socialService.getFollowings(userId, viewerId));
        } catch (BlockedUserException exception) {
            return "redirect:/profile/" + exception.getUserId();
        }
        return "sns/follow/list";
    }

    @PutMapping("/users/blocked-users/{userId}")
    @ResponseBody
    public BlockResponseDto block(@PathVariable Integer userId, Authentication authentication) {
        Integer meId = findUserId(authentication);
        socialService.block(meId, userId);
        return new BlockResponseDto(userId, true );
    }

    @DeleteMapping("/users/blocked-users/{userId}")
    @ResponseBody
    public BlockResponseDto unblock(@PathVariable Integer userId, Authentication authentication) {
        Integer meId = findUserId(authentication);
        socialService.unblock(meId, userId);
        return new BlockResponseDto(userId, false);
    }

    @PutMapping("/me/scraps/{postId}")
    @ResponseBody
    public ScrapResponseDto addScrap(@PathVariable Integer postId, Authentication authentication) {
        Integer userId = findUserId(authentication);
        socialService.addScrap(postId, userId);
        return new ScrapResponseDto( postId, true);
    }

    @DeleteMapping("/me/scraps/{postId}")
    @ResponseBody
    public ScrapResponseDto removeScrap(@PathVariable Integer postId, Authentication authentication) {
        Integer userId = findUserId(authentication);
        socialService.removeScrap(postId, userId);
        return new ScrapResponseDto( postId, false);
    }

    @GetMapping("/users/me/blocked")
    public String blockList(Authentication authentication, Model model) {
        Integer viewerId = findUserId(authentication);
        model.addAttribute("blocked", socialService.getBlocked(viewerId));
        return "sns/block/list";
    }

    @GetMapping("/me/scraps")
    public String scrapList(@RequestParam(name = "page", defaultValue = "0") int page,
                            Authentication authentication,
                            Model model) {
        Integer userId = findUserId(authentication);       // 내 목록이라 id 는 로그인 정보에서만 꺼낸다
        model.addAttribute("posts", postService.getScrappedPostSummaries(userId, page));
        return "sns/scrap/list";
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
