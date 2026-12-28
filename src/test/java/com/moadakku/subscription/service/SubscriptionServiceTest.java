package com.moadakku.subscription.service;

import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.event.NotificationEvent;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import java.time.LocalDate;
import java.time.LocalDateTime;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class SubscriptionServiceTest {

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Test
    @DisplayName("구독을 두 번 준비해도 PENDING 구독은 하나다")
    void prepareSubscription() {
        User user = saveUser();

        Subscription first = subscriptionService.prepareSubscription(user.getId());
        Subscription second = subscriptionService.prepareSubscription(user.getId());

        assertThat(first.getStatus()).isEqualTo(SubscriptionStatus.PENDING);
        assertThat(second.getId()).isEqualTo(first.getId());
    }

    @Test
    @DisplayName("1월 31일에 결제하면 다음 결제일은 2월 말일이다")
    void activateSubscription() {
        Subscription subscription = subscriptionService.prepareSubscription(saveUser().getId());

        subscriptionService.activateSubscription(
            subscription.getId(), LocalDateTime.of(2027, 1, 31, 15, 0));
        entityManager.flush();   // DB 제약 조건까지 확인

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription.getNextPaymentDate()).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(subscription.canUsePlus()).isTrue();
    }

    @Test
    @DisplayName("이미 구독 중이면 다시 구독할 수 없다")
    void prepareWhenAlreadySubscribed() {
        User user = saveUser();
        Subscription subscription = subscriptionService.prepareSubscription(user.getId());
        subscriptionService.activateSubscription(subscription.getId(), LocalDateTime.of(2027, 1, 31, 15, 0));

        assertThatThrownBy(() -> subscriptionService.prepareSubscription(user.getId()))
            .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("구독이 시작되고 만료될 때 알림을 한 번씩 보낸다")
    void sendSubscriptionNotifications() {
        User user = saveUser();
        Subscription subscription = saveActiveSubscription(user);
        subscriptionService.cancelSubscription(user.getId());

        LocalDateTime nextDay = LocalDateTime.of(2027, 3, 1, 0, 0);
        subscriptionService.expireOverdueSubscription(subscription.getId(), nextDay);
        subscriptionService.expireOverdueSubscription(subscription.getId(), nextDay);   // 다시 실행해도 한 번만

        assertThat(applicationEvents.stream(NotificationEvent.class).map(NotificationEvent::code))
            .containsExactly(NotificationTypeCode.SUBSCRIBE, NotificationTypeCode.SUBSCRIPTION_EXPIRE);
    }

    @Test
    @DisplayName("해지해도 종료일까지 플러스를 쓰고, 두 번 해지해도 결과가 같다")
    void cancelSubscription() {
        User user = saveUser();
        Subscription subscription = saveActiveSubscription(user);

        subscriptionService.cancelSubscription(user.getId());
        subscriptionService.cancelSubscription(user.getId());

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CANCEL_SCHEDULED);
        assertThat(subscription.isAutoRenew()).isFalse();
        assertThat(subscription.canUsePlus()).isTrue();
        assertThat(subscriptionService.getSubscription(user.getId()).nextChargeAt()).isNull();
    }
    @Test
    @DisplayName("해지한 구독은 종료일 다음 날 0시에 만료된다")
    void expireCanceledSubscription() {
        User user = saveUser();
        Subscription subscription = saveActiveSubscription(user);   // 종료일 2027-02-28
        subscriptionService.cancelSubscription(user.getId());

        LocalDateTime lastDay = LocalDateTime.of(2027, 2, 28, 0, 0);
        LocalDateTime nextDay = LocalDateTime.of(2027, 3, 1, 0, 0);

        assertThat(subscriptionService.findOverdueIds(lastDay)).doesNotContain(subscription.getId());
        assertThat(subscriptionService.findOverdueIds(nextDay)).contains(subscription.getId());
        assertThat(subscriptionService.expireOverdueSubscription(subscription.getId(), nextDay)).isTrue();
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
    }
    @Test
    @DisplayName("유료 기능은 처음 쓴 시각만 남고, 새로 결제하면 비워진다")
    void recordPlusUse() {
        User user = saveUser();
        assertThat(subscriptionService.canUsePlus(user.getId())).isFalse();

        Subscription subscription = saveActiveSubscription(user);
        assertThat(subscriptionService.canUsePlus(user.getId())).isTrue();

        subscriptionService.recordPlusUse(user.getId());
        LocalDateTime firstUsedAt = subscription.getFirstUsedAt();
        subscriptionService.recordPlusUse(user.getId());

        assertThat(firstUsedAt).isNotNull();
        assertThat(subscription.getFirstUsedAt()).isEqualTo(firstUsedAt);

        subscriptionService.renewSubscription(subscription.getId());
        assertThat(subscription.getFirstUsedAt()).isNull();
    }

    @Test
    @DisplayName("유예 중인 구독은 4일째 0시에 만료되고, 그 전에는 유지된다")
    void expireGraceSubscription() {
        Subscription subscription = saveActiveSubscription(saveUser());
        subscriptionService.startGracePeriod(subscription.getId());   // 결제일 2027-02-28

        assertThat(subscriptionService.expireOverdueSubscription(
            subscription.getId(), LocalDateTime.of(2027, 3, 2, 23, 59))).isFalse();
        assertThat(subscriptionService.expireOverdueSubscription(
            subscription.getId(), LocalDateTime.of(2027, 3, 3, 0, 0))).isTrue();
        assertThat(subscription.canUsePlus()).isFalse();
    }

    @Test
    @DisplayName("2월 말일에 갱신하면 다음 결제일은 3월 31일로 돌아온다")
    void renewSubscription() {
        Subscription subscription = saveActiveSubscription(saveUser());

        subscriptionService.renewSubscription(subscription.getId());

        assertThat(subscription.getNextPaymentDate()).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
    }

    @Test
    @DisplayName("결제에 실패하면 4일째 0시까지 유예하고, 다시 성공하면 구독 중으로 돌아온다")
    void graceAndRecover() {
        Subscription subscription = saveActiveSubscription(saveUser());

        subscriptionService.startGracePeriod(subscription.getId());
        entityManager.flush();
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.GRACE);
        assertThat(subscription.getGraceEndAt()).isEqualTo(LocalDateTime.of(2027, 3, 3, 0, 0));
        assertThat(subscription.canUsePlus()).isTrue();

        subscriptionService.renewSubscription(subscription.getId());
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription.getGraceEndAt()).isNull();
        assertThat(subscription.getNextPaymentDate()).isEqualTo(LocalDate.of(2027, 3, 31));
    }

    @Test
    @DisplayName("만료되면 플러스를 쓸 수 없고, 같은 구독으로 다시 구독할 수 있다")
    void expireAndResubscribe() {
        User user = saveUser();
        Subscription subscription = saveActiveSubscription(user);

        subscriptionService.expireSubscription(subscription.getId());
        entityManager.flush();
        assertThat(subscription.canUsePlus()).isFalse();

        Subscription prepared = subscriptionService.prepareSubscription(user.getId());
        subscriptionService.activateSubscription(prepared.getId(), LocalDateTime.of(2027, 5, 10, 12, 0));

        assertThat(prepared.getId()).isEqualTo(subscription.getId());
        assertThat(prepared.getNextPaymentDate()).isEqualTo(LocalDate.of(2027, 6, 10));
        assertThat(prepared.isAutoRenew()).isTrue();
    }
    @Test
    @DisplayName("유예 중에 탈퇴하면 결제를 멈추고 다음 0시에 만료된다")
    void cancelForWithdrawal() {
        User user = saveUser();
        Subscription subscription = saveActiveSubscription(user);
        subscriptionService.startGracePeriod(subscription.getId());
        long before = subscriptionService.countSubscribers();

        subscriptionService.cancelForWithdrawal(user.getId());
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CANCEL_SCHEDULED);
        assertThat(subscription.isAutoRenew()).isFalse();

        subscriptionService.expireOverdueSubscription(subscription.getId(), LocalDateTime.of(2027, 3, 1, 0, 0));
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
        assertThat(subscriptionService.countSubscribers()).isEqualTo(before - 1);
    }

    // 1월 31일에 결제한 구독 (다음 결제일 2월 28일)
    private Subscription saveActiveSubscription(User user) {
        Subscription subscription = subscriptionService.prepareSubscription(user.getId());
        subscriptionService.activateSubscription(subscription.getId(), LocalDateTime.of(2027, 1, 31, 15, 0));
        return subscription;
    }

    private User saveUser() {
        String id = "test" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(
            new User(id, "hash", id + "@example.com", id, SignupType.NORMAL));
    }
}
