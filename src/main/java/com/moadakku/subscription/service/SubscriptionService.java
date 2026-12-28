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
import com.moadakku.subscription.dto.SubscriptionCancelResponseDto;
import com.moadakku.subscription.dto.SubscriptionResponseDto;
import java.util.List;
import java.time.LocalDateTime;
import com.moadakku.notification.event.NotificationEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.moadakku.notification.event.NotificationEvent;
import org.springframework.context.ApplicationEventPublisher;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionHistoryRepository subscriptionHistoryRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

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
        eventPublisher.publishEvent(NotificationEvent.subscribe(subscription)); // 추가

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
    // 플러스 기능을 쓸 수 있는 회원인지
    public boolean canUsePlus(Integer userId) {
        return subscriptionRepository.findByUser_Id(userId)
            .map(Subscription::canUsePlus)
            .orElse(false);
    }
    // 플러스를 이용 중인 회원 수
    public long countSubscribers() {
        return subscriptionRepository.countByStatusIn(List.of(
            SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.GRACE));
    }

    // 유료 기능 사용 기록. 환불과 겹치지 않게 잠그고 저장한다
    @Transactional
    public void recordPlusUse(Integer userId) {
        subscriptionRepository.findByUserIdForUpdate(userId)
            .ifPresent(subscription -> subscription.recordPlusUse(LocalDateTime.now()));
    }

    // 내 구독 상태
    public SubscriptionResponseDto getSubscription(Integer userId) {
        return subscriptionRepository.findByUser_Id(userId)
            .map(SubscriptionResponseDto::from)
            .orElseGet(SubscriptionResponseDto::none);
    }

    // 해지 예약. 이미 해지했으면 같은 결과를 돌려준다
    @Transactional
    public SubscriptionCancelResponseDto cancelSubscription(Integer userId) {
        Subscription subscription = subscriptionRepository.findByUserIdForUpdate(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "해지할 구독이 없습니다."));

        if (subscription.getStatus() == SubscriptionStatus.ACTIVE) {
            subscription.cancel();
            subscriptionHistoryRepository.save(new SubscriptionHistory(subscription));
        } else if (subscription.getStatus() != SubscriptionStatus.CANCEL_SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "지금은 해지할 수 없는 구독 상태입니다.");
        }
        return SubscriptionCancelResponseDto.from(subscription);
    }
    // 회원 탈퇴: 다음 결제와 재시도를 멈춘다. 남은 기간 환불은 없다
    @Transactional
    public void cancelForWithdrawal(Integer userId) {
        subscriptionRepository.findByUserIdForUpdate(userId)
            .filter(subscription -> subscription.getStatus() == SubscriptionStatus.ACTIVE
                || subscription.getStatus() == SubscriptionStatus.GRACE)
            .ifPresent(subscription -> {
                subscription.cancel();
                subscriptionHistoryRepository.save(new SubscriptionHistory(subscription));
            });
    }
    // 만료할 구독 ID 목록
    public List<Integer> findOverdueIds(LocalDateTime now) {
        return subscriptionRepository.findOverdueIds(now);
    }

    // 구독 하나를 만료한다. 그사이 결제됐을 수 있어서 잠근 뒤 다시 확인한다
    @Transactional
    public boolean expireOverdueSubscription(Integer subscriptionId, LocalDateTime now) {
        Subscription subscription = getSubscriptionForUpdate(subscriptionId);
        if (!subscription.isOverdue(now)) {

            return false;
        }

        subscription.expire();
        subscriptionHistoryRepository.save(new SubscriptionHistory(subscription));
        eventPublisher.publishEvent(NotificationEvent.subscriptionExpire(subscription));
        return true;
    }


    // ---------- 아래는 이 클래스 안에서만 쓰는 메서드 ----------

    private Subscription getSubscriptionForUpdate(Integer subscriptionId) {
        return subscriptionRepository.findByIdForUpdate(subscriptionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "구독이 존재하지 않습니다."));
    }
}
