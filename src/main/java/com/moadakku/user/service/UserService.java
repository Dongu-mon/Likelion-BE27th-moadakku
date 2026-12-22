package com.moadakku.user.service;

import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.dto.SignupRequestDto;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.enums.VerificationPurpose;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserService {

    private final EmailVerificationRepository emailVerificationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PersistentLoginTokenService persistentLoginTokenService;
    private final PreferenceService preferenceService;


    // 일반 회원가입
    @Transactional
    public User registerUser(SignupRequestDto form) {

        validateSignupForm(form);

        LocalDateTime now = LocalDateTime.now();

        EmailVerification verification =
            validateSignupVerification(form, now);

        String passwordHash =
            passwordEncoder.encode(form.password());

        User user = new User(
            form.loginId(),
            passwordHash,
            form.email(),
            form.nickname(),
            SignupType.NORMAL
        );

        User savedUser = userRepository.save(user);

        // 선호 색상·테마도 같은 트랜잭션에서 저장
        preferenceService.save(savedUser, form.colorId(), form.themeId());

        verification.markUsed(LocalDateTime.now());

        return savedUser;
    }

    // 회원가입 이메일 인증정보 검증
    private EmailVerification validateSignupVerification(
            SignupRequestDto form,
            LocalDateTime now) {

        EmailVerification verification = emailVerificationRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                form.email(),
                VerificationPurpose.SIGNUP
            )
            .orElseThrow(() ->
                new SignupException(SignupException.Reason.VALIDATION,
                    "이메일 인증정보가 존재하지 않습니다."
                )
            );

        if (!Objects.equals(
                verification.getId(),
                form.verificationId())) {
            throw new SignupException(SignupException.Reason.VALIDATION,
                "유효하지 않은 이메일 인증정보입니다."
            );
        }

        if (!verification.isVerified()) {
            throw new SignupException(SignupException.Reason.VALIDATION,
                "이메일 인증을 완료해야 합니다."
            );
        }

        if (verification.isUsed()) {
            throw new SignupException(SignupException.Reason.CONFLICT,
                "이미 사용된 이메일 인증정보입니다."
            );
        }

        if (verification.isExpired(now)) {
            throw new SignupException(SignupException.Reason.VALIDATION,
                "이메일 인증 유효시간이 만료되었습니다."
            );
        }

        return verification;
    }

    // 회원가입 입력값 및 중복 검증
    private void validateSignupForm(SignupRequestDto form) {

        // 비밀번호 확인값 일치 검사
        if (!Objects.equals(form.password(), form.passwordConfirm())) {
            throw new SignupException(SignupException.Reason.VALIDATION,
                "비밀번호와 비밀번호 확인이 일치하지 않습니다."
            );
        }

        // 선호 색상·테마 선택 검사
        if (!preferenceService.getOptions().accepts(form.colorId(), form.themeId())) {
            throw new SignupException(SignupException.Reason.VALIDATION,
                "선호 색상과 테마를 하나씩 선택해야 합니다."
            );
        }

        // 아이디 중복 검사
        if (userRepository.existsByLoginId(form.loginId())) {
            throw new SignupException(SignupException.Reason.CONFLICT,
                "이미 사용 중인 아이디입니다."
            );
        }

        // 닉네임 중복 검사
        if (userRepository.existsByNickname(form.nickname())) {
            throw new SignupException(SignupException.Reason.CONFLICT,
                "이미 사용 중인 닉네임입니다."
            );
        }

        // 이메일 중복 검사
        if (userRepository.existsByEmail(form.email())) {
            throw new SignupException(SignupException.Reason.CONFLICT,
                "이미 등록된 이메일입니다."
            );
        }
    }

    // 관리자 대시보드: 탈퇴 제외 전체 회원 수
    @Transactional(readOnly = true)
    public long countUsersExcludingWithdrawn() {
        return userRepository.countByStatusNot(UserStatus.WITHDRAWN);
    }

    // 관리자 대시보드: 특정 시각 이후 가입 회원 수
    @Transactional(readOnly = true)
    public long countSignupsSince(LocalDateTime from) {
        return userRepository.countByCreatedAtGreaterThanEqual(from);
    }

    // 관리자 회원 목록 조회
    @Transactional(readOnly = true)
    public Page<User> searchUsers(String keyword, UserStatus status, Pageable pageable) {
        return userRepository.searchUsers(keyword, status, pageable);
    }

    // 관리자: 회원 상태 변경 (정상 <-> 정지)
    @Transactional
    public User changeStatusByAdmin(Integer userId, UserStatus newStatus) {
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));

        if (user.getStatus() == UserStatus.WITHDRAWN || user.isAdmin()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "탈퇴 회원이나 관리자 계정은 상태를 변경할 수 없습니다.");
        }

        switch (newStatus) {
            case ACTIVE -> user.activate();
            case SUSPENDED -> {
                user.suspend();
                // 정지 해제 후 이전 자동 로그인이 되살아나지 않도록 토큰 폐기
                persistentLoginTokenService.revokeAll(userId);
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "변경할 수 없는 상태입니다.");
        }
        return user;
    }


}
