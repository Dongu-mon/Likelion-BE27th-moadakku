package com.moadakku.user.service;

import com.moadakku.user.dto.MyPageResponse;
import com.moadakku.user.entity.KakaoLinkAccount;
import com.moadakku.user.entity.User;
import com.moadakku.user.entity.UserPreference;
import com.moadakku.user.repository.KakaoLinkAccountRepository;
import com.moadakku.user.repository.UserPreferenceRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyPageService {

    private final UserRepository userRepository;
    private final KakaoLinkAccountRepository kakaoLinkAccountRepository;
    private final UserPreferenceRepository userPreferenceRepository;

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

    private ResponseStatusException userNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다.");
    }
}
