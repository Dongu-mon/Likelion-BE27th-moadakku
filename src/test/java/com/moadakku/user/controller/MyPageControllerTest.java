package com.moadakku.user.controller;

import com.moadakku.color.dto.ColorResponseDto;
import com.moadakku.sns.service.SocialService;
import com.moadakku.theme.dto.ThemeResponseDto;
import com.moadakku.common.security.EmailVerificationSecurityConfig;
import com.moadakku.common.security.KakaoAuthenticationFailureHandler;
import com.moadakku.common.security.KakaoAuthenticationSuccessHandler;
import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.common.security.UserSessionValidationFilter;
import com.moadakku.post.dto.PostSummaryDto;
import com.moadakku.post.service.PostService;
import com.moadakku.user.dto.MyPageResponse;
import com.moadakku.user.dto.PreferenceOptions;
import com.moadakku.user.dto.PreferenceUpdateRequest;
import com.moadakku.user.dto.ProfileUpdateRequest;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.exception.DuplicateNicknameException;
import com.moadakku.user.exception.InvalidProfileImageException;
import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.service.MyPageService;
import com.moadakku.user.service.PreferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(MyPageController.class)
@Import(EmailVerificationSecurityConfig.class)
class MyPageControllerTest {

    private static final PreferenceOptions OPTIONS = new PreferenceOptions(
        List.of(new ColorResponseDto(1, "레드"), new ColorResponseDto(2, "블루")),
        List.of(new ThemeResponseDto(7, "빈티지")));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MyPageService myPageService;

    @MockitoBean
    private PreferenceService preferenceService;

    @MockitoBean
    private PostService postService;

    @MockitoBean
    private SocialService socialService;

    @MockitoBean
    private PersistentLoginTokenService persistentLoginTokenService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private KakaoAuthenticationSuccessHandler kakaoAuthenticationSuccessHandler;

    @MockitoBean
    private KakaoAuthenticationFailureHandler kakaoAuthenticationFailureHandler;

    @BeforeEach
    void stubFollowCounts() {
        when(socialService.getFollowCounts(any()))
            .thenReturn(new SocialService.FollowCounts(0, 0));
    }

    @Test
    @DisplayName("로그인한 회원은 자신의 닉네임과 소개를 볼 수 있다")
    void myPage() throws Exception {
        when(myPageService.getMyPage(1))
            .thenReturn(new MyPageResponse("sodam", null, "다꾸 기록", SignupType.NORMAL, true, null, null));
        when(postService.getMyPostSummaries(1, 0)).thenReturn(Page.empty());

        mockMvc.perform(loggedIn(get("/users/me")))
            .andExpect(status().isOk())
            .andExpect(view().name("user/mypage"))
            .andExpect(content().string(containsString("sodam")))
            .andExpect(content().string(containsString("다꾸 기록")))
            .andExpect(content().string(containsString("연결 해제")))
            .andExpect(content().string(containsString("아직 등록한 작품이 없어요.")));
    }

    @Test
    @DisplayName("내 작품의 내용과 좋아요 수가 보이고 상세 화면으로 연결된다")
    void myPosts() throws Exception {
        when(myPageService.getMyPage(1))
            .thenReturn(new MyPageResponse("sodam", null, null, SignupType.NORMAL, false, null, null));
        PostSummaryDto post = new PostSummaryDto(
            7, "봄 다이어리", null,"/uploads/posts/a.png", "sodam", null, LocalDateTime.now(), 3, 0, false, false, List.of(), List.of());
        when(postService.getMyPostSummaries(1, 1))
            .thenReturn(new PageImpl<>(List.of(post), PageRequest.of(1, 20), 21));

        mockMvc.perform(loggedIn(get("/users/me").param("page", "1")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("작품 21개")))
            .andExpect(content().string(containsString("봄 다이어리")))
            .andExpect(content().string(containsString("♡ 3")))
            .andExpect(content().string(containsString("href=\"/posts/7\"")))
            .andExpect(content().string(containsString("src=\"/uploads/posts/a.png\"")))
            .andExpect(content().string(containsString("href=\"/users/me?page=0\"")));
    }

    @Test
    @DisplayName("로그인하지 않으면 로그인 화면으로 이동한다")
    void guest() throws Exception {
        mockMvc.perform(get("/users/me").accept("text/html"))
            .andExpect(status().is3xxRedirection());

        verifyNoInteractions(myPageService);
    }

    @Test
    @DisplayName("프로필 수정 화면에 현재 닉네임과 소개가 채워진다")
    void profileForm() throws Exception {
        MockHttpServletRequestBuilder request = loggedIn(get("/users/me/profile"));
        when(myPageService.getProfileForm(1)).thenReturn(new ProfileUpdateRequest("sodam", "다꾸 기록", null));

        mockMvc.perform(request)
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("value=\"sodam\"")))
            .andExpect(content().string(containsString("다꾸 기록</textarea>")));
    }

    @Test
    @DisplayName("프로필을 저장하면 마이페이지로 이동한다")
    void updateProfile() throws Exception {
        mockMvc.perform(loggedIn(post("/users/me/profile"))
                .with(csrf()).param("nickname", "새닉네임").param("bio", "새 소개"))
            .andExpect(status().isSeeOther())
            .andExpect(redirectedUrl("/users/me"));

        verify(myPageService).updateProfile(1, new ProfileUpdateRequest("새닉네임", "새 소개", null));
    }

    @Test
    @DisplayName("소개의 줄바꿈은 한 글자로 세어 200자까지 저장된다")
    void bioLineBreakCountsAsOne() throws Exception {
        String bio = "가".repeat(100) + "\r\n" + "가".repeat(99);

        mockMvc.perform(loggedIn(multipart("/users/me/profile"))
                .with(csrf()).param("nickname", "새닉네임").param("bio", bio))
            .andExpect(redirectedUrl("/users/me"));

        ArgumentCaptor<ProfileUpdateRequest> request = ArgumentCaptor.forClass(ProfileUpdateRequest.class);
        verify(myPageService).updateProfile(eq(1), request.capture());
        assertThat(request.getValue().bio()).hasSize(200).doesNotContain("\r");
    }

    @Test
    @DisplayName("닉네임이 너무 짧거나 소개가 200자를 넘으면 입력값과 안내를 다시 보여준다")
    void invalidProfile() throws Exception {
        mockMvc.perform(loggedIn(post("/users/me/profile"))
                .with(csrf()).param("nickname", "a").param("bio", "가".repeat(201)))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("value=\"a\"")))
            .andExpect(content().string(containsString("닉네임은 2~20자로 입력해 주세요.")))
            .andExpect(content().string(containsString("소개는 200자까지 입력할 수 있어요.")));

        verify(myPageService, never()).updateProfile(any(), any());
    }

    @Test
    @DisplayName("이모지 한 개는 한 글자로 세어 닉네임으로 쓸 수 없다")
    void singleEmojiNickname() throws Exception {
        mockMvc.perform(loggedIn(post("/users/me/profile"))
                .with(csrf()).param("nickname", "😀"))
            .andExpect(status().isBadRequest());

        verify(myPageService, never()).updateProfile(any(), any());
    }

    @Test
    @DisplayName("저장된 선호 색상·테마가 선택된 채로 목록이 보인다")
    void preferenceForm() throws Exception {
        MockHttpServletRequestBuilder request = loggedIn(get("/users/me/preferences"));
        when(preferenceService.getOptions()).thenReturn(OPTIONS);
        when(preferenceService.getForm(1)).thenReturn(new PreferenceUpdateRequest(2, 7));

        String html = mockMvc.perform(request)
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("블루", "빈티지");
        assertThat(html).containsPattern("name=\"colorId\"[^>]*value=\"2\"[^>]*checked");
        assertThat(html).containsPattern("name=\"themeId\"[^>]*value=\"7\"[^>]*checked");
        assertThat(html).doesNotContainPattern("name=\"colorId\"[^>]*value=\"1\"[^>]*checked");
    }

    @Test
    @DisplayName("선호 색상·테마를 고르지 않거나 목록에 없는 값을 보내면 저장하지 않는다")
    void invalidPreference() throws Exception {
        MockHttpServletRequestBuilder request = loggedIn(post("/users/me/preferences"));
        when(preferenceService.getOptions()).thenReturn(OPTIONS);

        mockMvc.perform(request.with(csrf()).param("themeId", "99"))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("선호 색상을 골라 주세요.")))
            .andExpect(content().string(containsString("선호 테마를 골라 주세요.")));

        verify(preferenceService, never()).update(any(), any());
    }

    @Test
    @DisplayName("선호 색상·테마를 저장하면 선호 설정 화면으로 이동한다")
    void updatePreference() throws Exception {
        MockHttpServletRequestBuilder request = loggedIn(post("/users/me/preferences"));
        when(preferenceService.getOptions()).thenReturn(OPTIONS);

        mockMvc.perform(request.with(csrf()).param("colorId", "2").param("themeId", "7"))
            .andExpect(status().isSeeOther())
            .andExpect(redirectedUrl("/users/me/preferences"));

        verify(preferenceService).update(1, new PreferenceUpdateRequest(2, 7));
    }

    @Test
    @DisplayName("취향을 고르지 않은 카카오 가입 회원은 어느 화면을 열어도 선호 설정으로 이동한다")
    void preferenceRequired() throws Exception {
        when(preferenceService.isSelectionRequired(1)).thenReturn(true);

        mockMvc.perform(loggedIn(get("/users/me")).accept("text/html"))
            .andExpect(redirectedUrl("/users/me/preferences"));

        mockMvc.perform(loggedIn(get("/users/me/preferences")).accept("text/html"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("선호 색상과 테마를 하나씩 고르면")));
    }

    @Test
    @DisplayName("다른 회원의 닉네임이면 409와 중복 안내를 보여준다")
    void duplicateNickname() throws Exception {
        doThrow(new DuplicateNicknameException()).when(myPageService).updateProfile(eq(1), any());

        mockMvc.perform(loggedIn(post("/users/me/profile"))
                .with(csrf()).param("nickname", "중복닉네임").param("bio", ""))
            .andExpect(status().isConflict())
            .andExpect(content().string(containsString("이미 사용 중인 닉네임입니다.")));
    }

    @Test
    @DisplayName("올릴 수 없는 사진이면 안내와 함께 현재 사진을 다시 보여준다")
    void invalidImage() throws Exception {
        when(myPageService.getMyPage(1)).thenReturn(
            new MyPageResponse("sodam", "/uploads/profiles/now.png", null, SignupType.NORMAL, false, null, null));
        doThrow(new InvalidProfileImageException()).when(myPageService).updateProfile(eq(1), any());

        mockMvc.perform(loggedIn(multipart("/users/me/profile")
                    .file(new MockMultipartFile("profileImage", "a.gif", "image/gif", new byte[]{1})))
                .with(csrf()).param("nickname", "sodam"))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.")))
            .andExpect(content().string(containsString("/uploads/profiles/now.png")));
    }

    @Test
    @DisplayName("공통 헤더에 내 닉네임과 프로필 사진이 보인다")
    void headerProfile() throws Exception {
        when(myPageService.getMyPage(1))
            .thenReturn(new MyPageResponse("sodam", null, null, SignupType.NORMAL, false, null, null));
        when(postService.getMyPostSummaries(1, 0)).thenReturn(Page.empty());
        MockHttpServletRequestBuilder request = loggedIn(get("/users/me"));
        userRepository.findById(1).orElseThrow().changeProfileImage("/uploads/profiles/header.png");

        mockMvc.perform(request)
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("class=\"profile-menu__name\">sodam</span>")))
            .andExpect(content().string(containsString("src=\"/uploads/profiles/header.png\"")));
    }

    @Test
    @DisplayName("카카오를 연결하지 않은 회원에게 미연결 상태와 연결 버튼이 보인다")
    void kakaoNotLinked() throws Exception {
        when(myPageService.getMyPage(1))
            .thenReturn(new MyPageResponse("sodam", null, null, SignupType.NORMAL, false, null, null));
        when(postService.getMyPostSummaries(1, 0)).thenReturn(Page.empty());

        mockMvc.perform(loggedIn(get("/users/me")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("카카오 미연결")))
            .andExpect(content().string(containsString("href=\"/auth/kakao/link\"")));
    }

    @Test
    @DisplayName("카카오로 가입한 회원에게는 해제 버튼 대신 해제할 수 없다는 안내가 보인다")
    void kakaoUserCannotUnlink() throws Exception {
        when(myPageService.getMyPage(1))
            .thenReturn(new MyPageResponse("sodam", null, null, SignupType.KAKAO, true, null, null));
        when(postService.getMyPostSummaries(1, 0)).thenReturn(Page.empty());

        String html = mockMvc.perform(loggedIn(get("/users/me")))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("가입 계정은 해제할 수 없어요.");
        assertThat(html).doesNotContain("/users/me/kakao/unlink", "카카오 미연결");
    }

    private <T extends AbstractMockHttpServletRequestBuilder<T>> T loggedIn(T request) {
        User loginUser = new User("sodam12", "hash", "test@example.com", "sodam", SignupType.NORMAL);
        ReflectionTestUtils.setField(loginUser, "id", 1);
        when(userRepository.findById(1)).thenReturn(Optional.of(loginUser));
        when(preferenceService.getOptions()).thenReturn(new PreferenceOptions(List.of(), List.of()));
        when(preferenceService.getForm(1)).thenReturn(new PreferenceUpdateRequest(null, null));
        when(myPageService.getProfileForm(1)).thenReturn(new ProfileUpdateRequest("sodam", null, null));
        when(persistentLoginTokenService.isSessionTokenValid(any(), eq(1))).thenReturn(true);

        return request
            .with(user(new UserPrincipal(loginUser)))
            .sessionAttr(UserSessionValidationFilter.AUTHENTICATED_AT, System.currentTimeMillis());
    }
}
