package com.moadakku.user.service;

import com.moadakku.user.dto.MyPageResponse;
import com.moadakku.user.dto.ProfileUpdateRequest;
import com.moadakku.user.entity.KakaoLinkAccount;
import com.moadakku.user.entity.User;
import com.moadakku.user.entity.UserPreference;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.exception.DuplicateNicknameException;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import com.moadakku.user.repository.UserPreferenceRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyPageService {

    private final UserRepository userRepository;
    private final KakaoLinkAccountRepository kakaoLinkAccountRepository;
    private final UserPreferenceRepository userPreferenceRepository;
    private final PreferenceService preferenceService;
    private final ProfileImageStorage profileImageStorage;

    // 마이페이지에 보여줄 내 프로필 조회
    public MyPageResponse getMyPage(Integer userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(this::userNotFound);

        // 연결을 해제해도 행은 남아 있으므로 linked 값까지 확인
        boolean kakaoLinked = kakaoLinkAccountRepository.findByUser_Id(userId)
            .map(KakaoLinkAccount::isLinked)
            .orElse(false);

        // 가입할 때 취향을 받기 전에 만든 계정은 취향이 없을 수 있다
        UserPreference preference = userPreferenceRepository.findByUser_Id(userId).orElse(null);

        return MyPageResponse.of(user, kakaoLinked, preference);
    }

    // 프로필 수정 화면에 채울 현재 값 조회
    public ProfileUpdateRequest getProfileForm(Integer userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(this::userNotFound);
        UserPreference preference = userPreferenceRepository.findByUser_Id(userId).orElse(null);

        return new ProfileUpdateRequest(
            user.getNickname(),
            user.getBio(),
            null,
            preference == null ? null : preference.getColor().getId(),
            preference == null ? null : preference.getTheme().getId()
        );
    }

    // 프로필 수정
    @Transactional
    public void updateProfile(Integer userId, ProfileUpdateRequest request) {
        // 저장하는 동안 탈퇴·정지 처리와 겹쳐 상태가 되돌아가지 않도록 잠그고 조회
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(this::userNotFound);

        // 로그인 확인 직후 탈퇴·정지된 회원은 수정할 수 없다
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "프로필을 수정할 수 없는 회원 상태입니다.");
        }

        if (userRepository.existsByNicknameAndIdNot(request.nickname(), userId)) {
            throw new DuplicateNicknameException();
        }

        user.updateProfile(request.nickname(), request.bio());
        preferenceService.save(user, request.colorId(), request.themeId());
        if (request.hasProfileImage()) {
            changeProfileImage(user, request.profileImage());
        }

        try {
            userRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            // 중복 확인 직후 다른 회원이 같은 닉네임을 먼저 저장한 경우
            String message = exception.getMessage();
            if (message != null && message.contains("uk_user_nickname")) {
                throw new DuplicateNicknameException();
            }
            throw exception;
        }
    }

    private void changeProfileImage(User user, MultipartFile image) {
        String oldImageUrl = user.getProfileImageUrl();
        String newImageUrl = profileImageStorage.store(image);
        user.changeProfileImage(newImageUrl);

        // 파일은 DB처럼 롤백되지 않으므로 결과가 정해진 뒤 필요 없는 쪽을 지운다
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    profileImageStorage.delete(oldImageUrl);
                } else if (status == STATUS_ROLLED_BACK) {
                    profileImageStorage.delete(newImageUrl);
                }
            }
        });
    }

    private ResponseStatusException userNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다.");
    }
}
