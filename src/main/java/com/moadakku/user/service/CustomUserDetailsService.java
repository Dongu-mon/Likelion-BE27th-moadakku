package com.moadakku.user.service;

import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    // 로그인 아이디로 회원 조회 및 인증 정보 반환
    @Override
    public UserDetails loadUserByUsername(String loginId) {

        User user = userRepository.findByLoginId(loginId)
            .orElseThrow(() ->
                new UsernameNotFoundException("아이디 또는 비밀번호가 일치하지 않습니다.")
            );

        // 비밀번호가 없는 회원의 일반 로그인 방지
        if (user.getPasswordHash() == null) {
            throw new UsernameNotFoundException(
                "아이디 또는 비밀번호가 일치하지 않습니다."
            );
        }

        return new com.moadakku.common.security.MemberPrincipal(user);
    }
}