package com.moadakku.user.service;

import com.moadakku.color.entity.Color;
import com.moadakku.theme.entity.Theme;
import com.moadakku.color.repository.ColorRepository;
import com.moadakku.theme.repository.ThemeRepository;
import com.moadakku.user.dto.PreferenceOptions;
import com.moadakku.user.dto.PreferenceUpdateRequest;
import com.moadakku.user.entity.User;
import com.moadakku.user.entity.UserPreference;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserPreferenceRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

// 선호 색상·테마. 회원가입과 프로필 수정이 같은 목록과 저장 방식을 쓴다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PreferenceService {

    private final UserPreferenceRepository userPreferenceRepository;
    private final ColorRepository colorRepository;
    private final ThemeRepository themeRepository;
    private final UserRepository userRepository;

    // 화면에서 고를 수 있는 색상·테마 목록 조회
    public PreferenceOptions getOptions() {
        return PreferenceOptions.of(
            colorRepository.findAllByOrderByIdAsc(),
            themeRepository.findAllByOrderByIdAsc()
        );
    }

    // 선호 설정 화면에 채울 현재 값 조회. 아직 고르지 않았으면 비어 있다
    public PreferenceUpdateRequest getForm(Integer userId) {
        return userPreferenceRepository.findByUser_Id(userId)
            .map(preference -> new PreferenceUpdateRequest(
                preference.getColor().getId(), preference.getTheme().getId()))
            .orElseGet(() -> new PreferenceUpdateRequest(null, null));
    }

    // 선호 설정 수정
    @Transactional
    public void update(Integer userId, PreferenceUpdateRequest request) {
        // 동시에 저장해도 회원당 한 행만 생기도록 회원을 잠그고 조회
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."));

        // 로그인 확인 직후 탈퇴·정지된 회원은 수정할 수 없다
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "선호 설정을 수정할 수 없는 회원 상태입니다.");
        }

        save(user, request.colorId(), request.themeId());
    }

    // 취향은 회원당 한 행이므로 있으면 바꾸고, 없으면 새로 만든다
    @Transactional
    public void save(User user, Integer colorId, Integer themeId) {
        // 목록이 아직 DB에 없으면 고른 값이 없을 수 있다
        if (colorId == null || themeId == null) {
            return;
        }

        Color color = colorRepository.findById(colorId).orElseThrow(this::invalidPreference);
        Theme theme = themeRepository.findById(themeId).orElseThrow(this::invalidPreference);

        userPreferenceRepository.findByUser_Id(user.getId()).ifPresentOrElse(
            preference -> preference.change(color, theme),
            () -> userPreferenceRepository.save(new UserPreference(user, color, theme))
        );
    }

    // 카카오로 가입하면 취향을 고르는 단계가 없으므로, 로그인한 뒤 반드시 고르게 한다
    public boolean isSelectionRequired(Integer userId) {
        if (userPreferenceRepository.existsByUser_Id(userId)) {
            return false;
        }

        boolean kakaoUser = userRepository.findById(userId)
            .map(user -> user.getSignupType() == SignupType.KAKAO)
            .orElse(false);

        return kakaoUser && getOptions().isReady();
    }

    private ResponseStatusException invalidPreference() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "목록에 없는 색상이나 테마입니다.");
    }
}
