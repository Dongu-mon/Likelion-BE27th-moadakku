package com.moadakku.user.service;

import com.moadakku.user.dto.KakaoSignupRequestDto;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.entity.KakaoLinkAccount;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class KakaoSignupService {

    private final UserRepository userRepository;
    private final KakaoLinkAccountRepository kakaoLinkAccountRepository;
    private final EmailVerificationRepository emailVerificationRepository;

    @Transactional
    public User register(
            KakaoSignupRequestDto form,
            String socialUserId,
            String verifiedKakaoEmail) {

        if (socialUserId == null
                || socialUserId.isBlank()
                || socialUserId.length() > 50) {

            throw validation("카카오 인증정보가 올바르지 않습니다.");
        }

        if (kakaoLinkAccountRepository
                .existsBySocialUserId(socialUserId)) {

            throw conflict("이미 등록된 카카오 계정입니다.");
        }

        if (userRepository.existsByLoginId(form.loginId())) {
            throw conflict("이미 사용 중인 아이디입니다.");
        }

        if (userRepository.existsByNickname(form.nickname())) {
            throw conflict("이미 사용 중인 닉네임입니다.");
        }

        if (userRepository.existsByEmail(form.email())) {
            throw conflict("이미 등록된 이메일입니다. 기존 계정으로 로그인한 뒤 마이페이지에서 카카오 계정을 연결해주세요.");
        }

        EmailVerification verification = null;

        // 서버에서 확인한 카카오 인증 이메일만 인증 생략
        boolean trustedEmail =
            verifiedKakaoEmail != null
            && verifiedKakaoEmail.equals(form.email());

        if (!trustedEmail) {
            verification = validateVerification(form);
        }

        // 카카오 회원은 비밀번호 없이 가입
        User user = new User(
            form.loginId(),
            null,
            form.email(),
            form.nickname(),
            SignupType.KAKAO
        );

        User savedUser = userRepository.save(user);

        KakaoLinkAccount account =
            new KakaoLinkAccount(socialUserId, savedUser);

        kakaoLinkAccountRepository.save(account);

        if (verification != null) {
            verification.markUsed(LocalDateTime.now());
        }

        return savedUser;
    }

    private EmailVerification validateVerification(
            KakaoSignupRequestDto form) {

        if (form.verificationId() == null) {
            throw validation("이메일 인증이 필요합니다.");
        }

        EmailVerification verification =
            emailVerificationRepository
                .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                    form.email(),
                    VerificationPurpose.SIGNUP
                )
                .orElseThrow(() ->
                    validation("이메일 인증정보가 없습니다.")
                );

        if (!Objects.equals(
                verification.getId(),
                form.verificationId())) {

            throw validation("최신 이메일 인증정보가 아닙니다.");
        }

        if (!verification.isVerified()) {
            throw validation("이메일 인증을 완료해주세요.");
        }

        if (verification.isUsed()) {
            throw conflict("이미 사용된 인증정보입니다.");
        }

        if (verification.isExpired(LocalDateTime.now())) {
            throw validation("만료된 인증정보입니다.");
        }

        return verification;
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