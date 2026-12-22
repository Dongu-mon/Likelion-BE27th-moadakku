package com.moadakku.user.service;

import com.moadakku.user.dto.MyPageResponse;
import com.moadakku.user.dto.ProfileUpdateRequest;
import com.moadakku.user.entity.KakaoLinkAccount;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.exception.DuplicateNicknameException;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import com.moadakku.user.repository.UserPreferenceRepository;
import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MyPageServiceTest {

    private UserRepository userRepository;
    private KakaoLinkAccountRepository kakaoLinkAccountRepository;
    private MyPageService myPageService;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        kakaoLinkAccountRepository = mock(KakaoLinkAccountRepository.class);
        myPageService = new MyPageService(
            userRepository, kakaoLinkAccountRepository, mock(UserPreferenceRepository.class),
            mock(PreferenceService.class), mock(ProfileImageStorage.class));
        user = new User("sodam12", "hash", "test@example.com", "sodam", SignupType.NORMAL);
    }

    @Test
    @DisplayName("카카오를 연결한 적이 없으면 미연결로 조회된다")
    void notLinked() {
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(kakaoLinkAccountRepository.findByUser_Id(1)).thenReturn(Optional.empty());

        MyPageResponse response = myPageService.getMyPage(1);

        assertThat(response.nickname()).isEqualTo("sodam");
        assertThat(response.signupType()).isEqualTo(SignupType.NORMAL);
        assertThat(response.kakaoLinked()).isFalse();
    }

    @Test
    @DisplayName("카카오를 연결했으면 연결됨, 해제했으면 미연결로 조회된다")
    void linkedAndUnlinked() {
        KakaoLinkAccount account = new KakaoLinkAccount("12345", user);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(kakaoLinkAccountRepository.findByUser_Id(1)).thenReturn(Optional.of(account));

        assertThat(myPageService.getMyPage(1).kakaoLinked()).isTrue();

        account.unlink();

        assertThat(myPageService.getMyPage(1).kakaoLinked()).isFalse();
    }

    @Test
    @DisplayName("회원이 없으면 404 오류가 발생한다")
    void userNotFound() {
        when(userRepository.findById(1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> myPageService.getMyPage(1))
            .isInstanceOfSatisfying(
                ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND)
            );
    }

    @Test
    @DisplayName("닉네임과 소개를 수정한다")
    void updateProfile() {
        when(userRepository.findByIdForUpdate(1)).thenReturn(Optional.of(user));

        myPageService.updateProfile(1, new ProfileUpdateRequest(" 새닉네임 ", "첫 줄\r\n둘째 줄", null, null, null));

        assertThat(user.getNickname()).isEqualTo("새닉네임");
        assertThat(user.getBio()).isEqualTo("첫 줄\n둘째 줄");
    }

    @Test
    @DisplayName("다른 회원이 쓰는 닉네임이면 수정하지 않는다")
    void duplicateNickname() {
        when(userRepository.findByIdForUpdate(1)).thenReturn(Optional.of(user));
        when(userRepository.existsByNicknameAndIdNot("중복닉네임", 1)).thenReturn(true);

        assertThatThrownBy(() -> myPageService.updateProfile(1, new ProfileUpdateRequest("중복닉네임", null, null, null, null)))
            .isInstanceOf(DuplicateNicknameException.class);

        assertThat(user.getNickname()).isEqualTo("sodam");
    }

    @Test
    @DisplayName("동시에 같은 닉네임이 저장되어 DB에서 막히면 중복으로 처리한다")
    void duplicateNicknameAtDatabase() {
        when(userRepository.findByIdForUpdate(1)).thenReturn(Optional.of(user));
        doThrow(new DataIntegrityViolationException("Duplicate entry for key 'user.uk_user_nickname'"))
            .when(userRepository).flush();

        assertThatThrownBy(() -> myPageService.updateProfile(1, new ProfileUpdateRequest("새닉네임", null, null, null, null)))
            .isInstanceOf(DuplicateNicknameException.class);
    }

    @Test
    @DisplayName("사진을 고르지 않으면 이름이 빈 파일이 와도 기존 사진을 유지한다")
    void noImageSelected() {
        assertThat(new ProfileUpdateRequest("sodam", null,
            new MockMultipartFile("profileImage", "", null, new byte[0]), null, null).hasProfileImage()).isFalse();
        assertThat(new ProfileUpdateRequest("sodam", null,
            new MockMultipartFile("profileImage", "a.png", "image/png", new byte[0]), null, null).hasProfileImage()).isTrue();
    }

    @Test
    @DisplayName("탈퇴한 회원의 프로필은 수정하지 않는다")
    void withdrawnUser() {
        user.withdraw();
        when(userRepository.findByIdForUpdate(1)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> myPageService.updateProfile(1, new ProfileUpdateRequest("새닉네임", null, null, null, null)))
            .isInstanceOfSatisfying(
                ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN)
            );

        assertThat(user.getNickname()).isEqualTo("sodam");
    }
}
