package com.moadakku.payment.service;

import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.entity.PaymentMethod;
import com.moadakku.payment.repository.PaymentMethodRepository;
import com.moadakku.subscription.repository.SubscriptionRepository;
import com.moadakku.subscription.service.SubscriptionService;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 같은 구독을 동시에 결제해도 한 번만 결제되는지 확인한다.
 * 스레드마다 트랜잭션이 달라 롤백할 수 없으므로 만든 데이터를 직접 지운다.
 */
@SpringBootTest
class RenewalConcurrencyTest {

    @Autowired private SubscriptionPaymentService service;
    @Autowired private SubscriptionService subscriptionService;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PaymentMethodRepository paymentMethodRepository;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private TossPaymentClient toss;

    private Integer userId;
    private Integer subscriptionId;

    @AfterEach
    void cleanUp() {
        if (subscriptionId != null) {
            jdbc.update("DELETE FROM payment_history WHERE payment_id IN "
                + "(SELECT id FROM payment WHERE subscription_id = ?)", subscriptionId);
            jdbc.update("DELETE FROM payment WHERE subscription_id = ?", subscriptionId);
            jdbc.update("DELETE FROM subscription_history WHERE subscription_id = ?", subscriptionId);
            jdbc.update("DELETE FROM subscription WHERE id = ?", subscriptionId);
        }
        if (userId != null) {
            jdbc.update("DELETE FROM payment_method WHERE user_id = ?", userId);
            jdbc.update("DELETE FROM notification WHERE receiver_id = ?", userId);
            jdbc.update("DELETE FROM user WHERE id = ?", userId);
        }
    }

    @Test
    void 동시에_네_번_실행돼도_한_번만_결제한다() throws Exception {
        String id = "con" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User user = userRepository.save(new User(id, "hash", id + "@example.test", id, SignupType.NORMAL));
        userId = user.getId();
        subscriptionId = subscriptionService.prepareSubscription(userId).getId();
        subscriptionService.activateSubscription(subscriptionId, LocalDateTime.of(2001, 1, 31, 15, 0));
        paymentMethodRepository.save(new PaymentMethod(user, "customer", "billing", "11", "4330****123*"));
        when(toss.approve(anyString(), anyString(), anyString(), anyString(), anyInt())).thenAnswer(call -> {
            Thread.sleep(300);   // 승인을 기다리는 사이 다른 실행이 끼어들게 한다
            return new TossPaymentResponse("key", call.getArgument(2), "DONE", 2800, OffsetDateTime.now());
        });

        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> pay = () -> {
            start.await();
            return service.payRenewal(subscriptionId, LocalDateTime.of(2001, 2, 28, 10, 0)).isPresent();
        };
        int paidCount = 0;
        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            var results = IntStream.range(0, 4).mapToObj(i -> executor.submit(pay)).toList();
            start.countDown();
            for (Future<Boolean> result : results) {
                paidCount += result.get() ? 1 : 0;
            }
        }

        assertThat(paidCount).isEqualTo(1);
        verify(toss, times(1)).approve(anyString(), anyString(), anyString(), anyString(), anyInt());
        assertThat(subscriptionRepository.findById(subscriptionId).orElseThrow().getNextPaymentDate())
            .isEqualTo(LocalDate.of(2001, 3, 31));
    }
}
