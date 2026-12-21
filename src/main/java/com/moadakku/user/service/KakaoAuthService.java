package com.moadakku.user.service;

import com.moadakku.user.entity.KakaoLinkAccount;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KakaoAuthService {

    private final KakaoLinkAccountRepository kakaoLinkAccountRepository;

    public enum LoginState {
        EXISTING_MEMBER,
        SIGNUP_REQUIRED,
        UNLINKED_ACCOUNT
    }

    public record LoginResult(
        LoginState state,
        Integer userId
    ) {}

    // 카카오 회원번호로 기존 회원 및 연결 상태 확인
    public LoginResult resolveLogin(String socialUserId) {

        if (socialUserId == null
                || socialUserId.isBlank()
                || socialUserId.length() > 50) {

            throw new OAuth2AuthenticationException(
                new OAuth2Error("invalid_social_user_id")
            );
        }

        KakaoLinkAccount account = kakaoLinkAccountRepository
            .findBySocialUserId(socialUserId)
            .orElse(null);

        // 미등록 카카오 사용자
        if (account == null) {
            return new LoginResult(
                LoginState.SIGNUP_REQUIRED,
                null
            );
        }

        // 연결 해제된 카카오 계정
        if (!account.isLinked()) {
            return new LoginResult(
                LoginState.UNLINKED_ACCOUNT,
                null
            );
        }

        User user = account.getUser();

        // 정지 및 탈퇴 회원 로그인 차단
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new OAuth2AuthenticationException(
                new OAuth2Error("inactive_account")
            );
        }

        return new LoginResult(
            LoginState.EXISTING_MEMBER,
            user.getId()
        );
    }
}