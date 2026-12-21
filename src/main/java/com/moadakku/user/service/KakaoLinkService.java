package com.moadakku.user.service;

import com.moadakku.user.entity.KakaoLinkAccount;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class KakaoLinkService {

    private final UserRepository userRepository;
    private final KakaoLinkAccountRepository kakaoLinkAccountRepository;
    private final KakaoUnlinkClient kakaoUnlinkClient;

    // 카카오 계정 연결
    @Transactional
    public void link(Integer userId, String socialUserId) {

        User user = findActiveUser(userId);

        if (socialUserId == null
                || socialUserId.isBlank()
                || socialUserId.length() > 50) {

            throw validation("카카오 인증정보가 올바르지 않습니다.");
        }

        KakaoLinkAccount socialAccount =
            kakaoLinkAccountRepository
                .findBySocialUserId(socialUserId)
                .orElse(null);

        // 다른 회원에게 등록된 카카오 계정 연결 방지
        if (socialAccount != null
                && !Objects.equals(
                    socialAccount.getUser().getId(),
                    userId
                )) {

            throw conflict(
                "다른 회원에게 등록된 카카오 계정입니다."
            );
        }

        KakaoLinkAccount existingAccount =
            kakaoLinkAccountRepository
                .findByUser_Id(userId)
                .orElse(null);

        if (existingAccount != null) {

            if (!existingAccount.getSocialUserId()
                    .equals(socialUserId)) {

                throw conflict(
                    "이미 등록된 다른 카카오 계정이 있습니다."
                );
            }

            // 기존 카카오 연결 정보 재사용
            existingAccount.relink();
            return;
        }

        kakaoLinkAccountRepository.save(
            new KakaoLinkAccount(socialUserId, user)
        );
    }

    // 카카오 계정 연결 해제
    @Transactional
    public void unlink(Integer userId) {

        User user = findActiveUser(userId);

        // 카카오 가입 회원은 연결 해제 불가
        if (user.getSignupType() == SignupType.KAKAO) {
            throw validation(
                "카카오로 가입한 회원은 연결을 해제할 수 없습니다."
            );
        }

        KakaoLinkAccount account =
            kakaoLinkAccountRepository
                .findByUser_Id(userId)
                .orElseThrow(() ->
                    validation("연결된 카카오 계정이 없습니다.")
                );

        if (!account.isLinked()) {
            throw validation(
                "이미 연결 해제된 카카오 계정입니다."
            );
        }

        // 외부 API 성공 확인 후 DB 행 삭제 없이 연결 상태 변경
        kakaoUnlinkClient.unlink(account.getSocialUserId());
        account.unlink();
    }

    private User findActiveUser(Integer userId) {

        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() ->
                validation("회원 정보를 찾을 수 없습니다.")
            );

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw validation(
                "정상 상태의 회원만 이용할 수 있습니다."
            );
        }

        return user;
    }

    private SignupException validation(String message) {
        return new SignupException(
            SignupException.Reason.VALIDATION,
            message
        );
    }

    private SignupException conflict(String message) {
        return new SignupException(
            SignupException.Reason.CONFLICT,
            message
        );
    }
}