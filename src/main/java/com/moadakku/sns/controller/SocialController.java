package com.moadakku.sns.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.sns.dto.BlockResponseDto;
import com.moadakku.sns.dto.BlockUserDto;
import com.moadakku.sns.dto.FollowResponseDto;
import com.moadakku.sns.dto.FollowUserDto;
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
        model.addAttribute("followers", socialService.getFollowers(userId, viewerId));
        model.addAttribute("followings", socialService.getFollowings(userId, viewerId));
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

    @GetMapping("/users/me/blocked")
    public String blockList(Authentication authentication, Model model) {
        Integer viewerId = findUserId(authentication);
        model.addAttribute("blocked", socialService.getBlocked(viewerId));
        return "sns/block/list";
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
