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
import com.moadakku.subscription.enums.SubscriptionStatus;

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
    // 정기결제나 유예 중 결제 성공
    @Transactional
    public void renewSubscription(Integer subscriptionId) {
        Subscription subscription = getSubscriptionForUpdate(subscriptionId);
        if (!subscription.canUsePlus()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "갱신할 수 없는 구독입니다.");
        }

        SubscriptionStatus before = subscription.getStatus();
        subscription.renew();
        if (before != subscription.getStatus()) {   // 유예 → 구독 중으로 바뀔 때만 이력을 남긴다
            subscriptionHistoryRepository.save(new SubscriptionHistory(subscription));
        }
    }

    // 정기결제 첫 실패. 이미 유예 중이면 기간을 다시 늘리지 않는다
    @Transactional
    public void startGracePeriod(Integer subscriptionId) {
        Subscription subscription = getSubscriptionForUpdate(subscriptionId);
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            return;
        }

        subscription.startGracePeriod();
        subscriptionHistoryRepository.save(new SubscriptionHistory(subscription));
    }

    // 환불 성공. 이미 만료됐으면 아무것도 하지 않는다
    @Transactional
    public void expireSubscription(Integer subscriptionId) {
        Subscription subscription = getSubscriptionForUpdate(subscriptionId);
        if (!subscription.canUsePlus()) {
            return;
        }

        subscription.expire();
        subscriptionHistoryRepository.save(new SubscriptionHistory(subscription));
    }

    // ---------- 아래는 이 클래스 안에서만 쓰는 메서드 ----------

    private Subscription getSubscriptionForUpdate(Integer subscriptionId) {
        return subscriptionRepository.findByIdForUpdate(subscriptionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "구독이 존재하지 않습니다."));
    }
}
