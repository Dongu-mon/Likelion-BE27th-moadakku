package com.moadakku.profile.service;

import com.moadakku.profile.dto.ProfileDto;
import com.moadakku.sns.repository.BlockRepository;
import com.moadakku.sns.repository.FollowRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
@AllArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;


    public ProfileDto getProfile(Integer targetId, Integer viewerId) {
        // 탈퇴·정지 회원의 프로필은 보이지 않는다(작품 목록과 같은 기준)
        User user = userRepository.findById(targetId)
            .filter(u -> u.getStatus() == UserStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다."));

        boolean me = viewerId != null && viewerId.equals(targetId);
        boolean following = viewerId != null && !me &&
            followRepository.existsByFollowerIdAndFollowingId(viewerId, targetId);
        boolean blocked = viewerId != null && !me
            && blockRepository.existsByBlockerIdAndBlockedId(viewerId, targetId);
        boolean blockedMe = viewerId != null && !me
            && blockRepository.existsByBlockerIdAndBlockedId(targetId, viewerId);

        return new ProfileDto(
            user.getId(),
            user.getNickname(),
            user.getBio(),
            user.getProfileImageUrl(),
            followRepository.countByFollowingId(targetId),
            followRepository.countByFollowerId(targetId),
            following,
            blocked,
            blockedMe,
            me
        );
    }
}
