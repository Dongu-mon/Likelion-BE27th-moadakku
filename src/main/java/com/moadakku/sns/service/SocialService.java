package com.moadakku.sns.service;

import com.moadakku.sns.entity.Follow;
import com.moadakku.sns.repository.FollowRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SocialService {

    private final FollowRepository followRepository;
    private final UserRepository userRepository;

    @Transactional
    public void follow(Integer meId, Integer targetId) {

        User me = userRepository.findById(meId)
            .orElseThrow(() -> new IllegalStateException("회원 정보를 찾을 수 없습니다"));

        User target = userRepository.findById(targetId)
            .orElseThrow(() -> new IllegalStateException("존재하지 않는 회원입니다"));

        if (target.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalStateException("존재하지 않는 회원입니다");
        }

        if (!followRepository.existsByFollowerIdAndFollowingId(meId, targetId)) {
            followRepository.save(new Follow(me, target));
        }

    }

}
