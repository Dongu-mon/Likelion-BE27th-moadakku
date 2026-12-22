package com.moadakku.user.service;

import com.moadakku.user.dto.NicknameAvailabilityResponse;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NicknameAvailabilityService {

    private final UserRepository userRepository;

    // 닉네임 사용 가능 여부 확인
    public NicknameAvailabilityResponse checkAvailability(String nickname) {

        validateNickname(nickname);

        // 닉네임 중복 검사
        boolean available = !userRepository.existsByNickname(nickname);

        return new NicknameAvailabilityResponse(available);
    }

    // 로그인한 회원의 닉네임 사용 가능 여부 확인. 내 닉네임은 제외한다
    public NicknameAvailabilityResponse checkAvailability(String nickname, Integer userId) {

        validateNickname(nickname);

        boolean available = !userRepository.existsByNicknameAndIdNot(nickname, userId);

        return new NicknameAvailabilityResponse(available);
    }

    // 닉네임 형식 검사
    private void validateNickname(String nickname) {
        if (nickname == null || nickname.isBlank() || nickname.length() < 2 || nickname.length() > 20) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "닉네임은 2~20자로 입력해야 합니다."
            );
        }
    }
}
