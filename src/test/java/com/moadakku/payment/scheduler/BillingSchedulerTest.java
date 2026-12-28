package com.moadakku.payment.scheduler;

import com.moadakku.common.enums.SchedulerJobName;
import com.moadakku.common.repository.SchedulerLogRepository;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.event.NotificationEvent;
import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.entity.PaymentMethod;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.exception.TossPaymentUnknownException;
import com.moadakku.payment.repository.PaymentMethodRepository;
import com.moadakku.payment.repository.PaymentRepository;
import com.moadakku.payment.service.TossPaymentClient;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.subscription.repository.SubscriptionRepository;
import com.moadakku.subscription.service.SubscriptionService;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 정기결제와 재시도를 시각별로 실행해 본다. 토스만 가짜로 바꾸고 로컬 MySQL을 쓰며 데이터는 롤백된다.
 * 로컬 DB에 있던 구독이 결제 대상으로 잡히지 않게 오래된 날짜를 쓴다.
 */
@SpringBootTest
@Transactional
@RecordApplicationEvents
class BillingSchedulerTest {

    // 1월 31일에 구독해서 다음 결제일은 2월 말일
    private static final LocalDateTime STARTED_AT = LocalDateTime.of(2001, 1, 31, 15, 0);
    private static final LocalDate BILLING_DATE = LocalDate.of(2001, 2, 28);

    @Autowired private BillingScheduler scheduler;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private SubscriptionService subscriptionService;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PaymentMethodRepository paymentMethodRepository;
    @Autowired private SchedulerLogRepository schedulerLogRepository;
    @Autowired private ApplicationEvents events;
    @MockitoBean private TossPaymentClient toss;

    private Subscription subscription;
    private String card;

    @BeforeEach
    void setUp() {
        subscription = createSubscription();
        card = billingKey(subscription);
        whenApprove(card).thenAnswer(call -> paid(call.getArgument(2)));
    }

    @Test
    void 결제일_10시에_한_번만_결제하고_원래_날짜로_한_달_늘린다() {
        scheduler.payMorning(BILLING_DATE.minusDays(1).atTime(10, 0));
        verifyApproved(0);

        scheduler.payMorning(BILLING_DATE.atTime(10, 0));
        scheduler.payMorning(BILLING_DATE.atTime(10, 0));
        scheduler.payAfternoon(BILLING_DATE.atTime(12, 0));
        reload();

        verifyApproved(1);
        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription.getNextPaymentDate()).isEqualTo(LocalDate.of(2001, 3, 31));
        assertThat(historyCount(PaymentStatus.PAID)).isEqualTo(1);
        // setUp에서 구독할 때 보낸 것뿐
        assertThat(notices(NotificationTypeCode.SUBSCRIBE)).hasSize(1);
    }

    @Test
    void 계속_실패하면_3일_동안_정확히_9번_시도하고_매번_알린다() {
        reject(card);

        for (int day = 0; day < 4; day++) {
            LocalDate date = BILLING_DATE.plusDays(day);
            scheduler.payMorning(date.atTime(10, 0));
            scheduler.payAfternoon(date.atTime(12, 0));
            scheduler.payAfternoon(date.atTime(14, 0));
        }
        reload();

        verifyApproved(9);
        assertThat(historyCount(PaymentStatus.FAILED)).isEqualTo(9);
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.GRACE);
        assertThat(subscription.getGraceEndAt()).isEqualTo(LocalDateTime.of(2001, 3, 3, 0, 0));

        List<String> notices = notices(NotificationTypeCode.PAYMENT_FAIL);
        assertThat(notices).hasSize(9);
        assertThat(notices.get(0)).contains("2월 28일 12시에 다시 시도할게요.", "한도 초과");
        assertThat(notices.get(2)).contains("3월 1일 10시에 다시 시도할게요.");
        assertThat(notices.get(8)).contains("오늘까지 결제되지 않으면 구독이 종료돼요.");
    }

    @Test
    void 두_번째에_성공하면_구독_중으로_돌아오고_더_시도하지_않는다() {
        doThrow(rejected()).doAnswer(call -> paid(call.getArgument(2)))
            .when(toss).approve(eq(card), anyString(), anyString(), anyString(), anyInt());

        scheduler.payMorning(BILLING_DATE.atTime(10, 0));
        scheduler.payAfternoon(BILLING_DATE.atTime(12, 0));
        scheduler.payAfternoon(BILLING_DATE.atTime(14, 0));
        scheduler.payMorning(BILLING_DATE.plusDays(1).atTime(10, 0));
        reload();

        verifyApproved(2);
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription.getNextPaymentDate()).isEqualTo(LocalDate.of(2001, 3, 31));
        assertThat(notices(NotificationTypeCode.PAYMENT_FAIL)).hasSize(1);
    }

    @Test
    void 해지_예약과_탈퇴한_회원은_결제하지_않는다() {
        Subscription withdrawn = createSubscription();
        String withdrawnCard = billingKey(withdrawn);
        jdbc.update("UPDATE subscription SET status = 'CANCEL_SCHEDULED', is_auto_renew = 0 WHERE id = ?",
            subscription.getId());
        withdrawn.getUser().withdraw();
        entityManager.flush();
        entityManager.clear();

        scheduler.payMorning(BILLING_DATE.atTime(10, 0));

        verifyApproved(0);
        verify(toss, never()).approve(eq(withdrawnCard), anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void 한_회원이_실패해도_다른_회원은_결제하고_건수를_남긴다() {
        doThrow(new IllegalStateException("예상하지 못한 오류"))
            .when(toss).approve(eq(card), anyString(), anyString(), anyString(), anyInt());
        Subscription other = createSubscription();
        whenApprove(billingKey(other)).thenAnswer(call -> paid(call.getArgument(2)));

        scheduler.payMorning(BILLING_DATE.atTime(10, 0));

        entityManager.flush();
        entityManager.refresh(other);
        assertThat(other.getNextPaymentDate()).isEqualTo(LocalDate.of(2001, 3, 31));
        // 카드 문제가 아니면 유예로 바꾸지 않는다
        reload();
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        var log = schedulerLogRepository.findAll().getLast();
        assertThat(log.getJobName()).isEqualTo(SchedulerJobName.RECURRING_PAYMENT);
        assertThat(log.getSuccessCount()).isEqualTo(1);
        assertThat(log.getFailCount()).isEqualTo(1);
    }

    @Test
    void 결과를_모르면_다음_시각에_조회해서_이미_결제됐으면_다시_결제하지_않는다() {
        loseResponse();
        String orderId = payment().getOrderId();
        when(toss.findByOrderId(orderId)).thenReturn(Optional.of(paid(orderId)));

        scheduler.payAfternoon(BILLING_DATE.atTime(12, 0));
        reload();

        verifyApproved(1);
        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(subscription.getNextPaymentDate()).isEqualTo(LocalDate.of(2001, 3, 31));
    }

    @Test
    void 결과를_모르던_결제가_토스에_없으면_새_주문번호로_다시_결제한다() {
        loseResponse();
        String orderId = payment().getOrderId();
        doAnswer(call -> paid(call.getArgument(2)))
            .when(toss).approve(eq(card), anyString(), anyString(), anyString(), anyInt());

        scheduler.payAfternoon(BILLING_DATE.atTime(12, 0));
        reload();

        verifyApproved(2);
        assertThat(payment().getOrderId()).isNotEqualTo(orderId);
        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(historyCount(PaymentStatus.FAILED)).isEqualTo(1);
        assertThat(historyCount(PaymentStatus.PAID)).isEqualTo(1);
    }

    @Test
    void 결과를_모르는_사이_해지해도_결제됐으면_기간을_늘리고_해지_예약은_유지한다() {
        loseResponse();
        String orderId = payment().getOrderId();
        when(toss.findByOrderId(orderId)).thenReturn(Optional.of(paid(orderId)));
        jdbc.update("UPDATE subscription SET status = 'CANCEL_SCHEDULED', is_auto_renew = 0 WHERE id = ?",
            subscription.getId());
        entityManager.clear();

        scheduler.payAfternoon(BILLING_DATE.atTime(12, 0));
        reload();

        verifyApproved(1);
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CANCEL_SCHEDULED);
        assertThat(subscription.getEndAt()).isEqualTo(LocalDateTime.of(2001, 3, 31, 15, 0));
    }

    @Test
    void 서버가_꺼져_10시를_놓쳐도_12시에_결제한다() {
        scheduler.payAfternoon(BILLING_DATE.atTime(12, 0));

        verifyApproved(1);
        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.PAID);
    }

    // 10시 정기결제에서 토스 응답을 받지 못하고 두 시간이 지난 상황
    private void loseResponse() {
        doThrow(new TossPaymentUnknownException())
            .when(toss).approve(eq(card), anyString(), anyString(), anyString(), anyInt());
        when(toss.findByOrderId(anyString())).thenReturn(Optional.empty());

        scheduler.payMorning(BILLING_DATE.atTime(10, 0));
        reload();
        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.READY);
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(notices(NotificationTypeCode.PAYMENT_FAIL)).isEmpty();

        jdbc.update("UPDATE payment SET updated_at = ? WHERE id = ?",
            LocalDateTime.now().minusHours(2), payment().getId());
        entityManager.clear();
    }

    private void reload() {
        entityManager.flush();
        entityManager.clear();
        subscription = subscriptionRepository.findById(subscription.getId()).orElseThrow();
    }

    private Payment payment() {
        return paymentRepository.findBySubscription_IdAndBillingDate(subscription.getId(), BILLING_DATE).orElseThrow();
    }

    private long historyCount(PaymentStatus status) {
        return entityManager.createQuery("select count(h) from PaymentHistory h "
                + "where h.payment.subscription.id = :id and h.status = :status", Long.class)
            .setParameter("id", subscription.getId()).setParameter("status", status).getSingleResult();
    }

    private List<String> notices(NotificationTypeCode code) {
        return events.stream(NotificationEvent.class)
            .filter(event -> event.code() == code && event.receiverId().equals(subscription.getUser().getId()))
            .map(NotificationEvent::content).toList();
    }

    private void verifyApproved(int times) {
        verify(toss, times(times)).approve(eq(card), anyString(), anyString(), anyString(), eq(2800));
    }

    private void reject(String billingKey) {
        doThrow(rejected()).when(toss).approve(eq(billingKey), anyString(), anyString(), anyString(), anyInt());
    }

    private org.mockito.stubbing.OngoingStubbing<TossPaymentResponse> whenApprove(String billingKey) {
        return when(toss.approve(eq(billingKey), anyString(), anyString(), anyString(), anyInt()));
    }

    private TossPaymentRejectedException rejected() {
        return new TossPaymentRejectedException("REJECT_CARD_PAYMENT", "한도 초과");
    }

    private TossPaymentResponse paid(String orderId) {
        return new TossPaymentResponse("key-" + orderId, orderId, "DONE", 2800,
            OffsetDateTime.parse("2001-02-28T10:00:05+09:00"));
    }

    private String billingKey(Subscription subscription) {
        return "billing-" + subscription.getUser().getLoginId();
    }

    private Subscription createSubscription() {
        String id = "bil" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User user = userRepository.saveAndFlush(new User(id, "hash", id + "@example.test", id, SignupType.NORMAL));
        Subscription created = subscriptionService.prepareSubscription(user.getId());
        subscriptionService.activateSubscription(created.getId(), STARTED_AT);
        paymentMethodRepository.save(new PaymentMethod(user, UUID.randomUUID().toString(), "billing-" + id, "11", "4330****123*"));
        entityManager.flush();
        return created;
    }
}
