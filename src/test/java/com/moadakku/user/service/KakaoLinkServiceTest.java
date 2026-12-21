package com.moadakku.user.service;

import com.moadakku.user.entity.KakaoLinkAccount;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class KakaoLinkServiceTest {

    private UserRepository userRepository;
    private KakaoLinkAccountRepository linkRepository;
    private KakaoUnlinkClient unlinkClient;
    private KakaoLinkService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        linkRepository = mock(KakaoLinkAccountRepository.class);
        unlinkClient = mock(KakaoUnlinkClient.class);
        service = new KakaoLinkService(userRepository, linkRepository, unlinkClient);
    }

    @Test
    void localLinkChangesOnlyAfterSuccessfulRemoteUnlink() {
        User user = normalUser();
        KakaoLinkAccount account = new KakaoLinkAccount("123456789", user);
        when(userRepository.findByIdForUpdate(1)).thenReturn(Optional.of(user));
        when(linkRepository.findByUser_Id(1)).thenReturn(Optional.of(account));

        doAnswer(invocation -> {
            assertThat(account.isLinked()).isTrue();
            return null;
        }).when(unlinkClient).unlink("123456789");

        service.unlink(1);

        verify(unlinkClient).unlink("123456789");
        assertThat(account.isLinked()).isFalse();
    }

    @Test
    void remoteFailureLeavesLocalLinkUnchanged() {
        User user = normalUser();
        KakaoLinkAccount account = new KakaoLinkAccount("123456789", user);
        when(userRepository.findByIdForUpdate(1)).thenReturn(Optional.of(user));
        when(linkRepository.findByUser_Id(1)).thenReturn(Optional.of(account));

        doThrow(new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR))
            .when(unlinkClient).unlink("123456789");

        assertThatThrownBy(() -> service.unlink(1))
            .isInstanceOf(ResponseStatusException.class);

        assertThat(account.isLinked()).isTrue();
    }

    @Test
    void kakaoSignupCannotUnlink() {
        User user = new User("sodam12", null, "test@example.com", "sodam", SignupType.KAKAO);
        when(userRepository.findByIdForUpdate(1)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.unlink(1)).isInstanceOf(SignupException.class);

        verifyNoInteractions(unlinkClient);
    }

    private User normalUser() {
        return new User("sodam12", "hash", "test@example.com", "sodam", SignupType.NORMAL);
    }
}
