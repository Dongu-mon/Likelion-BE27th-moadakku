package com.moadakku.payment.repository;

import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.entity.PaymentHistory;
import com.moadakku.payment.entity.PaymentMethod;
import com.moadakku.payment.enums.PaymentMethodStatus;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.repository.SubscriptionRepository;
import com.moadakku.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 로컬 MySQL(schema.sql 적용)에서 엔티티 매핑과 조회 쿼리를 확인한다. 테스트 데이터는 롤백된다.
 */
@SpringBootTest
@Transactional
class PaymentRepositoryTest {

    private static final LocalDate BILLING_DATE = LocalDate.of(2026, 12, 27);

    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PaymentMethodRepository paymentMethodRepository;
    @Autowired private PaymentHistoryRepository paymentHistoryRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;

    private User user;
    private Subscription subscription;
    private PaymentMethod card;

    @BeforeEach
    void setUp() {
        user = insertUser();
        subscription = subscriptionRepository.save(new Subscription(user));
        card = paymentMethodRepository.save(
            new PaymentMethod(user, "customer-1", "billing-1", "국민", "4330****1234"));
    }

    @Test
    void 결제를_저장하고_결제_주기로_찾는다() {
        Payment payment = paymentRepository.save(newPayment());
        payment.approve("payment-key", LocalDateTime.of(2026, 12, 27, 10, 0));
        entityManager.flush();
        entityManager.clear();

        Payment found = paymentRepository
            .findBySubscription_IdAndBillingDate(subscription.getId(), BILLING_DATE).orElseThrow();

        assertThat(found.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(found.getAmount()).isEqualTo(2800);
        assertThat(found.getApprovedAt()).isEqualTo(LocalDateTime.of(2026, 12, 27, 10, 0));
        assertThat(paymentRepository.findByIdForUpdate(found.getId())).isPresent();
        assertThat(paymentRepository
            .findBySubscription_IdAndBillingDate(subscription.getId(), BILLING_DATE.plusDays(1))).isEmpty();
    }

    @Test
    void 같은_결제_주기에는_결제를_두_건_만들_수_없다() {
        paymentRepository.saveAndFlush(newPayment());

        assertThatThrownBy(() -> paymentRepository.saveAndFlush(newPayment()))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 교체한_카드는_사용_중인_카드로_조회되지_않는다() {
        card.deactivate();
        PaymentMethod newCard = paymentMethodRepository.save(
            new PaymentMethod(user, "customer-1", "billing-2", "신한", "5120****5678"));
        entityManager.flush();

        assertThat(paymentMethodRepository.findByUser_IdAndStatus(user.getId(), PaymentMethodStatus.ACTIVE))
            .get().extracting(PaymentMethod::getId).isEqualTo(newCard.getId());
    }

    @Test
    void 오늘_환불한_이력이_있는지_확인한다() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        Payment payment = paymentRepository.save(newPayment());
        payment.approve("payment-key", LocalDateTime.now());
        paymentHistoryRepository.save(new PaymentHistory(payment));
        assertThat(refundedSince(today)).isFalse();   // 결제 성공 이력만 있을 때

        payment.refund();
        PaymentHistory refund = paymentHistoryRepository.saveAndFlush(
            new PaymentHistory(payment, "고객 환불 요청", null));
        assertThat(refundedSince(today)).isTrue();

        // 어제 환불한 것으로 바꾸면 오늘은 다시 구독할 수 있다
        jdbc.update("UPDATE payment_history SET created_at = ? WHERE id = ?", today.minusSeconds(1), refund.getId());
        assertThat(refundedSince(today)).isFalse();
    }

    private boolean refundedSince(LocalDateTime from) {
        return paymentHistoryRepository.existsByPayment_Subscription_IdAndStatusAndCreatedAtGreaterThanEqual(
            subscription.getId(), PaymentStatus.REFUNDED, from);
    }

    private Payment newPayment() {
        return new Payment(subscription, card, UUID.randomUUID().toString(), 2800, BILLING_DATE);
    }

    private User insertUser() {
        String key = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        jdbc.update("INSERT INTO user (login_id, password_hash, email, nickname, role, status) "
            + "VALUES (?, 'x', ?, ?, 'USER', 'ACTIVE')", "p" + key, key + "@example.test", "p" + key);
        Integer id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
        return entityManager.find(User.class, id);
    }
}
