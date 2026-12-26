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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class SubscriptionServiceTest {

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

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

    private User saveUser() {
        String id = "test" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(
            new User(id, "hash", id + "@example.com", id, SignupType.NORMAL));
    }
}
