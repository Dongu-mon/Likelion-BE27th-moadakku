package com.moadakku.sns.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.sns.dto.FollowResponseDto;
import com.moadakku.sns.repository.FollowRepository;
import com.moadakku.sns.service.SocialService;
import com.moadakku.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

@Controller
@RequiredArgsConstructor
@RestController
public class SocialController {

    private final SocialService socialService;
    private final FollowRepository followRepository;

    @PutMapping("/users/{userId}/followers/me")
    public FollowResponseDto follow(@PathVariable Integer userId, Authentication authentication) {
        Integer meId = findUserId(authentication);
        socialService.follow(meId, userId);
        return new FollowResponseDto(userId, true, followRepository.countByFollowingId(userId));
    }

    @DeleteMapping("/users/{userId}/followers/me")
    public FollowResponseDto unFollow(@PathVariable Integer userId, Authentication authentication) {
        Integer meId = findUserId(authentication);
        socialService.unFollow(meId, userId);
        return new FollowResponseDto(userId, false, followRepository.countByFollowingId(userId));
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
