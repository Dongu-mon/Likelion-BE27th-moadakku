package com.moadakku.user.service;

import com.moadakku.color.entity.Color;
import com.moadakku.theme.entity.Theme;
import com.moadakku.color.repository.ColorRepository;
import com.moadakku.theme.repository.ThemeRepository;
import com.moadakku.user.dto.MyPageResponse;
import com.moadakku.user.dto.ProfileUpdateRequest;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.exception.DuplicateNicknameException;
import com.moadakku.user.repository.UserPreferenceRepository;
import com.moadakku.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class MyPageIntegrationTest {

    @Autowired
    private MyPageService myPageService;

    @Autowired
    private PreferenceService preferenceService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserPreferenceRepository userPreferenceRepository;

    @Autowired
    private ColorRepository colorRepository;

    @Autowired
    private ThemeRepository themeRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("수정한 프로필이 DB에 저장되고, 내 닉네임을 그대로 두어도 중복으로 막히지 않는다")
    void updateProfile() {
        User user = saveUser();

        myPageService.updateProfile(user.getId(), new ProfileUpdateRequest(user.getNickname(), "새 소개", null, null, null));
        entityManager.clear();

        MyPageResponse response = myPageService.getMyPage(user.getId());
        assertThat(response.nickname()).isEqualTo(user.getNickname());
        assertThat(response.bio()).isEqualTo("새 소개");
        assertThat(response.kakaoLinked()).isFalse();
    }

    @Test
    @DisplayName("다른 회원의 닉네임으로는 바꿀 수 없다")
    void duplicateNickname() {
        User user = saveUser();
        User other = saveUser();

        assertThatThrownBy(() -> myPageService.updateProfile(
                user.getId(), new ProfileUpdateRequest(other.getNickname(), null, null, null, null)))
            .isInstanceOf(DuplicateNicknameException.class);
    }

    @Test
    @DisplayName("선호 색상·테마를 처음 고르면 저장되고, 다시 고르면 같은 행이 바뀐다")
    void changePreference() {
        User user = saveUser();
        Color color = colorRepository.save(new Color(randomName()));
        Color otherColor = colorRepository.save(new Color(randomName()));
        Theme theme = themeRepository.save(new Theme(randomName()));

        savePreference(user, color.getId(), theme.getId());
        Integer preferenceId = userPreferenceRepository.findByUser_Id(user.getId()).orElseThrow().getId();
        savePreference(user, otherColor.getId(), theme.getId());

        MyPageResponse response = myPageService.getMyPage(user.getId());
        assertThat(response.colorName()).isEqualTo(otherColor.getName());
        assertThat(response.themeName()).isEqualTo(theme.getName());
        assertThat(myPageService.getProfileForm(user.getId()).colorId()).isEqualTo(otherColor.getId());
        assertThat(userPreferenceRepository.findByUser_Id(user.getId()).orElseThrow().getId())
            .isEqualTo(preferenceId);
    }

    @Test
    @DisplayName("취향이 없는 카카오 가입 회원만 선택이 필요하고, 고르고 나면 필요 없어진다")
    void selectionRequired() {
        Color color = colorRepository.save(new Color(randomName()));
        Theme theme = themeRepository.save(new Theme(randomName()));
        String id = "kakao" + randomName();
        User kakaoUser = userRepository.saveAndFlush(
            new User(null, null, id + "@example.com", id, SignupType.KAKAO));

        assertThat(preferenceService.isSelectionRequired(kakaoUser.getId())).isTrue();
        assertThat(preferenceService.isSelectionRequired(saveUser().getId())).isFalse();

        savePreference(kakaoUser, color.getId(), theme.getId());

        assertThat(preferenceService.isSelectionRequired(kakaoUser.getId())).isFalse();
    }

    private void savePreference(User user, Integer colorId, Integer themeId) {
        myPageService.updateProfile(user.getId(),
            new ProfileUpdateRequest(user.getNickname(), null, null, colorId, themeId));
        entityManager.flush();
        entityManager.clear();
    }

    private String randomName() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private User saveUser() {
        String id = "test" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(
            new User(id, "hash", id + "@example.com", id, SignupType.NORMAL));
    }
}
