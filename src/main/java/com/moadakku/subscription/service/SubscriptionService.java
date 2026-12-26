package com.moadakku.subscription.service;

import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.entity.SubscriptionHistory;
import com.moadakku.subscription.repository.SubscriptionHistoryRepository;
import com.moadakku.subscription.repository.SubscriptionRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionHistoryRepository subscriptionHistoryRepository;
    private final UserRepository userRepository;

    // 결제 전 준비: 구독이 없으면 PENDING으로 만들고, 있으면 기존 구독을 쓴다
    @Transactional
    public Subscription prepareSubscription(Integer userId) {
        // 버튼을 두 번 눌러도 구독이 하나만 생기도록 회원을 먼저 잠근다
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다."));

        Subscription subscription = subscriptionRepository.findByUser_Id(userId)
            .orElseGet(() -> subscriptionRepository.save(new Subscription(user)));

        if (subscription.canUsePlus()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 모꾸 플러스를 구독 중입니다.");
        }
        return subscription;
    }

    // 첫 결제나 재구독 결제 성공
    @Transactional
    public void activateSubscription(Integer subscriptionId, LocalDateTime approvedAt) {
        Subscription subscription = getSubscriptionForUpdate(subscriptionId);
        if (subscription.canUsePlus()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 활성화된 구독입니다.");
        }

        subscription.activate(approvedAt);
        subscriptionHistoryRepository.save(new SubscriptionHistory(subscription));
    }

    // ---------- 아래는 이 클래스 안에서만 쓰는 메서드 ----------

    private Subscription getSubscriptionForUpdate(Integer subscriptionId) {
        return subscriptionRepository.findByIdForUpdate(subscriptionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "구독이 존재하지 않습니다."));
    }
}
