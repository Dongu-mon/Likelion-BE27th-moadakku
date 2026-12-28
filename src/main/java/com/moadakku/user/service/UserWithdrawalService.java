package com.moadakku.user.service;

import com.moadakku.user.entity.User;
import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.moadakku.subscription.service.SubscriptionService;

@Service
@RequiredArgsConstructor
public class UserWithdrawalService {

    private final UserRepository userRepository;
    private final PersistentLoginTokenService persistentLoginTokenService;
    private final SubscriptionService subscriptionService;

    @Transactional
    public void withdraw(Integer userId) {

        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "회원 정보를 찾을 수 없습니다."
                )
            );

        if (user.getStatus() != UserStatus.ACTIVE) {

            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "탈퇴할 수 없는 회원 상태입니다."
            );
        }

        // 회원 정보를 삭제하지 않고 상태만 변경
        user.withdraw();
        subscriptionService.cancelForWithdrawal(userId);
        persistentLoginTokenService.revokeAll(userId);
    }

}
