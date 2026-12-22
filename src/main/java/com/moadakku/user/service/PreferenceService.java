package com.moadakku.user.service;

import com.moadakku.color.entity.Color;
import com.moadakku.theme.entity.Theme;
import com.moadakku.color.repository.ColorRepository;
import com.moadakku.theme.repository.ThemeRepository;
import com.moadakku.user.dto.PreferenceOptions;
import com.moadakku.user.entity.User;
import com.moadakku.user.entity.UserPreference;
import com.moadakku.user.enums.SignupType;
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
