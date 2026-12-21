package com.moadakku.user.service;

import com.moadakku.user.dto.LoginIdAvailabilityResponse;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoginIdAvailabilityService {

    private final UserRepository userRepository;

    // 아이디 사용 가능 여부 확인
    public LoginIdAvailabilityResponse checkAvailability(String loginId) {

        // 아이디 형식 검사
        if (loginId == null || !loginId.matches("[a-z0-9]{4,20}")) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "아이디는 영문 소문자와 숫자 4~20자로 입력해야 합니다."
            );
        }

        // 아이디 중복 검사
        boolean available = !userRepository.existsByLoginId(loginId);

        return new LoginIdAvailabilityResponse(available);
    }
}
