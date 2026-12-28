package com.moadakku.payment.controller;

import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.event.NotificationEvent;
import com.moadakku.payment.dto.TossBillingKeyResponse;
import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.entity.PaymentHistory;
import com.moadakku.payment.entity.PaymentMethod;
import com.moadakku.payment.enums.PaymentMethodStatus;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.payment.exception.TossPaymentRejectedException;
import com.moadakku.payment.exception.TossPaymentUnknownException;
import com.moadakku.payment.repository.PaymentHistoryRepository;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 카드 등록부터 구독 시작까지 확인한다. 토스만 가짜로 바꾸고 로컬 MySQL을 쓰며 데이터는 롤백된다.
 */
@SpringBootTest
@Transactional
@RecordApplicationEvents
class SubscriptionPaymentControllerTest {

    private static final String URL = "/api/me/subscription-payments";
    private static final OffsetDateTime APPROVED_AT = OffsetDateTime.parse("2027-01-31T15:00:00+09:00");

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private UserRepository userRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private SubscriptionService subscriptionService;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PaymentMethodRepository paymentMethodRepository;
    @Autowired private PaymentHistoryRepository paymentHistoryRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ApplicationEvents events;
    @MockitoBean private TossPaymentClient toss;

    private MockMvc mvc;
    private User me;
    private MockHttpSession session;
    private final String password = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        me = createUser();
        session = loginSession(me);
        when(toss.issueBillingKey(anyString(), anyString())).thenAnswer(call -> new TossBillingKeyResponse(
            "billing-" + call.getArgument(0), call.getArgument(1),
            new TossBillingKeyResponse.Card("11", "43301234****123*")));
        when(toss.approve(anyString(), anyString(), anyString(), anyString(), anyInt())).thenAnswer(call ->
            new TossPaymentResponse("key-" + call.getArgument(2), call.getArgument(2), "DONE",
                call.getArgument(4), APPROVED_AT));
    }

    @Test
    void 카드를_등록하고_결제하면_구독이_시작된다() throws Exception {
        request("auth-1").andExpect(status().isCreated())
            .andExpect(jsonPath("$.amount").value(2800))
            .andExpect(jsonPath("$.status").value("READY"))
            .andExpect(content().string(not(containsString("billing-"))));
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.PENDING);

        Payment payment = payment();
        confirm(payment.getId()).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PAID"))
            .andExpect(jsonPath("$.periodEnd").value(containsString("2027-02-28T15:00")));
        // 확인 버튼을 다시 눌러도 같은 결과만 돌려준다
        confirm(payment.getId()).andExpect(status().isOk());
        entityManager.flush();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription().getNextPaymentDate()).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(historyCount(payment, PaymentStatus.PAID)).isEqualTo(1);
        verify(toss, times(1)).approve(anyString(), anyString(), anyString(), anyString(), anyInt());
        assertThat(events.stream(NotificationEvent.class)
            .filter(event -> event.code() == NotificationTypeCode.SUBSCRIBE)).hasSize(1);

        request("auth-2").andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("이미 모꾸 플러스를 구독 중입니다."));
    }

    @Test
    void 카드만_등록하면_결제하지_않고_확인_화면을_보여준다() throws Exception {
        requestPayment().andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("등록된 카드가 없습니다."));
        mvc.perform(login(get("/plus/checkout"))).andExpect(redirectedUrl("/plus"));

        registerCard("auth-1").andExpect(status().isCreated())
            .andExpect(jsonPath("$.company").value("국민카드"))
            .andExpect(jsonPath("$.lastNumber").value("123*"))
            .andExpect(content().string(not(containsString("billing-"))));

        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.PENDING);
        assertThat(paymentRepository.findFirstBySubscription_IdAndStatusOrderByIdDesc(
            subscription().getId(), PaymentStatus.READY)).isEmpty();
        verify(toss, never()).approve(anyString(), anyString(), anyString(), anyString(), anyInt());
        mvc.perform(login(get("/plus/checkout"))).andExpect(status().isOk())
            .andExpect(view().name("subscription/checkout"))
            .andExpect(content().string(containsString("국민카드 •••• 123*")))
            .andExpect(content().string(containsString("2,800원 결제하기")));

        // 취소하고 바로 다른 카드를 등록해도 막히지 않음
        registerCard("auth-2").andExpect(status().isCreated());
    }

    @Test
    void 결제가_끝나면_완료_화면과_관리_화면에_카드를_보여준다() throws Exception {
        registerCard("auth-1");
        requestPayment();
        Integer paymentId = payment().getId();
        confirm(paymentId).andExpect(status().isOk());

        mvc.perform(login(get("/plus/complete?paymentId=" + paymentId))).andExpect(status().isOk())
            .andExpect(view().name("subscription/complete"))
            .andExpect(content().string(containsString("국민카드 •••• 123*")))
            .andExpect(content().string(containsString("2027.01.31")))
            .andExpect(content().string(containsString("2027.02.28")));
        mvc.perform(login(get("/plus/checkout"))).andExpect(redirectedUrl("/plus/manage"));
        mvc.perform(login(get("/plus/manage")))
            .andExpect(content().string(containsString("등록된 결제 수단")))
            .andExpect(content().string(containsString("•••• •••• •••• 123*")));

        // 다른 회원은 볼 수 없음
        mvc.perform(get("/plus/complete?paymentId=" + paymentId).session(loginSession(createUser())))
            .andExpect(redirectedUrl("/plus/manage"));
    }

    @Test
    void 결제에_실패하면_구독하지_않고_다른_카드로_다시_결제할_수_있다() throws Exception {
        doThrow(new TossPaymentRejectedException("REJECT_CARD_PAYMENT", "한도 초과"))
            .when(toss).approve(eq("billing-auth-1"), anyString(), anyString(), anyString(), anyInt());
        request("auth-1");
        Payment payment = payment();
        String firstOrderId = payment.getOrderId();

        confirm(payment.getId()).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("한도 초과"));
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.PENDING);
        assertThat(historyCount(payment, PaymentStatus.FAILED)).isEqualTo(1);

        request("auth-2").andExpect(status().isCreated()).andExpect(jsonPath("$.paymentId").value(payment.getId()));
        entityManager.flush();
        PaymentMethod card = paymentMethodRepository
            .findByUser_IdAndStatus(me.getId(), PaymentMethodStatus.ACTIVE).orElseThrow();
        assertThat(card.getBillingKey()).isEqualTo("billing-auth-2");
        assertThat(payment.getOrderId()).isNotEqualTo(firstOrderId);

        confirm(payment.getId()).andExpect(status().isOk());
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
    }

    @Test
    void 환불한_날에는_다시_구독할_수_없다() throws Exception {
        request("auth-1");
        Payment payment = payment();
        confirm(payment.getId());
        payment.refund();
        paymentHistoryRepository.saveAndFlush(new PaymentHistory(payment, "고객 환불 요청", null));
        subscription().expire();
        entityManager.flush();

        request("auth-2").andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value(containsString("환불한 날에는")));
    }

    @Test
    void 환불하면_구독이_바로_끝나고_알림을_보낸다() throws Exception {
        Integer id = subscribe().getId();
        mvc.perform(login(get("/plus/manage")))
            .andExpect(content().string(containsString("data-payment-id=\"" + id + "\"")));

        Payment payment = paymentRepository.findById(id).orElseThrow();
        refund(payment).andExpect(status().isOk())
            .andExpect(jsonPath("$.paymentId").value(id))
            .andExpect(jsonPath("$.refundStatus").value("REFUNDED"))
            .andExpect(jsonPath("$.refundedAt").value(containsString("+09:00")));
        entityManager.flush();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(historyCount(payment, PaymentStatus.REFUNDED)).isEqualTo(1);
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
        assertThat(subscription().isAutoRenew()).isFalse();
        assertThat(events.stream(NotificationEvent.class)
            .filter(event -> event.code() == NotificationTypeCode.REFUND).map(NotificationEvent::content).toList())
            .singleElement().asString().contains("2,800원");

        // 다시 눌러도 취소를 또 요청하지 않고, 그날은 다시 구독할 수 없다
        refund(payment).andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("이미 환불한 결제입니다."));
        verify(toss, times(1)).cancel(eq(payment.getPaymentKey()), anyString());
        request("auth-2").andExpect(status().isConflict());
    }

    @Test
    void 여섯_시간이_지났거나_플러스_기능을_썼으면_사유를_보여주고_거절한다() throws Exception {
        Payment payment = subscribe();
        String late = "결제 후 6시간이 지나 환불할 수 없습니다.";
        String used = "모꾸 플러스 기능을 사용해 환불할 수 없습니다.";

        setColumn("Payment", "approvedAt", payment.getId(), LocalDateTime.now().minusHours(6).minusMinutes(1));
        refund(payment).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(late));
        mvc.perform(login(get("/plus/manage"))).andExpect(content().string(containsString(late)))
            .andExpect(content().string(not(containsString("id=\"refundButton\""))));

        setColumn("Payment", "approvedAt", payment.getId(), LocalDateTime.now().minusHours(5).minusMinutes(59));
        setColumn("Subscription", "firstUsedAt", subscription().getId(), LocalDateTime.now());
        refund(payment).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(used));

        verify(toss, never()).cancel(anyString(), anyString());
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
    }

    @Test
    void 환불_결과를_모르면_그대로_두고_다시_시도하면_토스에서_확인한다() throws Exception {
        Payment payment = subscribe();
        when(toss.cancel(anyString(), anyString())).thenThrow(new TossPaymentUnknownException());
        when(toss.findByOrderId(payment.getOrderId()))
            .thenReturn(Optional.of(tossPayment(payment, "DONE")), Optional.of(tossPayment(payment, "CANCELED")));

        refund(payment).andExpect(status().isServiceUnavailable());
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);

        refund(payment).andExpect(status().isOk());
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
    }

    @Test
    void 토스가_환불을_거절하면_구독을_유지한다() throws Exception {
        Payment payment = subscribe();
        when(toss.cancel(anyString(), anyString()))
            .thenThrow(new TossPaymentRejectedException("NOT_CANCELABLE_PAYMENT", "취소할 수 없는 결제입니다."));

        refund(payment).andExpect(status().isBadRequest());
        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(historyCount(payment, PaymentStatus.REFUNDED)).isZero();
    }

    @Test
    void 내_결제와_환불_내역을_최신순으로_조회한다() throws Exception {
        getPayments(session, "").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        Payment payment = subscribe();
        Subscription subscription = subscription();
        PaymentMethod card = payment.getPaymentMethod();
        LocalDate today = LocalDate.now();
        savePayment(subscription, card, today.minusMonths(2), PaymentStatus.PAID);
        savePayment(subscription, card, today.minusMonths(1), PaymentStatus.PAID);
        savePayment(subscription, card, today.minusMonths(3), PaymentStatus.FAILED);   // 목록에 안 나온다

        getPayments(session, "?size=2").andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.items.length()").value(2))
            .andExpect(jsonPath("$.items[0].paymentId").value(payment.getId()))
            .andExpect(jsonPath("$.items[0].amount").value(2800))
            .andExpect(jsonPath("$.items[0].refundable").value(true))
            .andExpect(jsonPath("$.items[0].refundedAt").isEmpty())
            .andExpect(jsonPath("$.items[1].approvedAt").value(containsString(today.minusMonths(1).toString())))
            .andExpect(jsonPath("$.items[1].refundable").value(false))
            .andExpect(content().string(not(containsString(payment.getPaymentKey()))))
            .andExpect(content().string(not(containsString("billing-"))));
        getPayments(session, "?size=2&page=1").andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].approvedAt").value(containsString(today.minusMonths(2).toString())));

        refund(payment).andExpect(status().isOk());
        getPayments(session, "")
            .andExpect(jsonPath("$.items[0].status").value("REFUNDED"))
            .andExpect(jsonPath("$.items[0].refundable").value(false))
            .andExpect(jsonPath("$.items[0].refundedAt").value(containsString("+09:00")));
    }

    @Test
    void 결제_내역은_내_것만_보이고_잘못된_페이지는_400() throws Exception {
        subscribe();

        getPayments(loginSession(createUser()), "").andExpect(jsonPath("$.totalElements").value(0));
        for (String query : new String[]{"?page=-1", "?size=0", "?size=101"}) {
            getPayments(session, query).andExpect(status().isBadRequest());
        }
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void 다른_회원의_결제는_환불할_수_없다() throws Exception {
        Payment payment = subscribe();
        mvc.perform(post(URL + "/{id}/refund", payment.getId()).session(loginSession(createUser())).with(csrf()))
            .andExpect(status().isNotFound());
        verify(toss, never()).cancel(anyString(), anyString());
    }

    @Test
    void 다른_회원의_결제는_404이고_로그인하지_않으면_401() throws Exception {
        request("auth-1");
        Integer paymentId = payment().getId();

        mvc.perform(post(URL + "/{id}/confirm", paymentId).session(loginSession(createUser())).with(csrf()))
            .andExpect(status().isNotFound());
        mvc.perform(post(URL + "/{id}/confirm", paymentId).with(csrf())).andExpect(status().isUnauthorized());
        verify(toss, never()).approve(anyString(), anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void 카드_인증_값이_없으면_400() throws Exception {
        request("").andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("카드 인증 정보가 없습니다."));
    }

    @Test
    void 구독_화면은_구독_전에만_결제_버튼을_보여준다() throws Exception {
        for (String url : new String[]{"/plus", "/plus/success", "/plus/fail"}) {
            mvc.perform(login(get(url))).andExpect(status().isOk())
                .andExpect(view().name("subscription/guide"))
                .andExpect(content().string(containsString("id=\"subscribeButton\"")))
                .andExpect(content().string(containsString("data-api-url=\"" + URL + "\"")));
        }

        request("auth-1");
        confirm(payment().getId());
        mvc.perform(login(get("/plus"))).andExpect(redirectedUrl("/plus/manage"));
        mvc.perform(login(get("/plus/manage"))).andExpect(status().isOk())
            .andExpect(view().name("subscription/manage"))
            .andExpect(content().string(containsString("구독 중")))
            .andExpect(content().string(containsString("data-api-url=\"" + URL + "\"")))
            .andExpect(content().string(not(containsString("id=\"subscribeButton\""))));
    }

    @Test
    void 유예_중에_직접_결제하면_구독_중으로_돌아온다() throws Exception {
        LocalDate billingDate = startGrace();
        mvc.perform(login(get("/plus/manage")))
            .andExpect(content().string(containsString("id=\"manualPayButton\"")))
            .andExpect(content().string(containsString("결제 대기(유예)")));

        payManually().andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"));
        entityManager.flush();

        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription().getNextPaymentDate()).isAfter(billingDate);
        Payment payment = paymentRepository
            .findBySubscription_IdAndBillingDate(subscription().getId(), billingDate).orElseThrow();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        // 남은 재시도 대상에서 빠지고, 다시 눌러도 결제하지 않는다
        assertThat(paymentRepository.findRetrySubscriptionIds(LocalDateTime.now()))
            .doesNotContain(subscription().getId());
        payManually().andExpect(status().isConflict());
        verify(toss, times(1)).approve(eq("billing-grace"), anyString(), anyString(), anyString(), eq(2800));
        mvc.perform(login(get("/plus/manage"))).andExpect(content().string(not(containsString("manualPayButton"))));
    }

    @Test
    void 수동결제가_거절되면_유예를_유지하고_알림을_보낸다() throws Exception {
        startGrace();
        LocalDateTime graceEndAt = subscription().getGraceEndAt();
        doThrow(new TossPaymentRejectedException("REJECT_CARD_PAYMENT", "한도 초과"))
            .when(toss).approve(eq("billing-grace"), anyString(), anyString(), anyString(), anyInt());

        payManually().andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("한도 초과"));

        assertThat(subscription().getStatus()).isEqualTo(SubscriptionStatus.GRACE);
        assertThat(subscription().getGraceEndAt()).isEqualTo(graceEndAt);
        assertThat(events.stream(NotificationEvent.class)
            .filter(event -> event.code() == NotificationTypeCode.PAYMENT_FAIL)).hasSize(1);
    }

    @Test
    void 유예_중이_아니면_수동결제할_수_없다() throws Exception {
        payManually().andExpect(status().isConflict());   // 구독한 적 없음

        startGrace();
        subscriptionRepository.flush();
        entityManager.createQuery("update Subscription s set s.graceEndAt = :past where s.id = :id")
            .setParameter("past", LocalDateTime.now().minusMinutes(1))
            .setParameter("id", subscription().getId()).executeUpdate();
        entityManager.clear();
        payManually().andExpect(status().isConflict());   // 유예 기간이 끝남

        mvc.perform(post(URL + "/manual").with(csrf())).andExpect(status().isUnauthorized());
        verify(toss, never()).approve(anyString(), anyString(), anyString(), anyString(), anyInt());
    }

    // 결제일이 된 구독이 결제에 실패해 유예 중인 상태로 만든다. 결제일을 돌려준다
    private Payment subscribe() throws Exception {
        request("auth-1");
        Integer id = payment().getId();
        confirm(id).andExpect(status().isOk());
        setColumn("Payment", "approvedAt", id, LocalDateTime.now());
        return paymentRepository.findById(id).orElseThrow();
    }

    private void savePayment(Subscription subscription, PaymentMethod card, LocalDate date, PaymentStatus status) {
        Payment payment = new Payment(subscription, card, UUID.randomUUID().toString(), 2800, date);
        if (status == PaymentStatus.PAID) {
            payment.approve("key-" + date, date.atTime(10, 0));
        } else {
            payment.fail();
        }
        paymentRepository.saveAndFlush(payment);
    }

    private ResultActions getPayments(MockHttpSession session, String query) throws Exception {
        return mvc.perform(get(URL + query).session(session));
    }

    private void setColumn(String entity, String field, Integer id, LocalDateTime value) {
        entityManager.flush();
        entityManager.createQuery("update " + entity + " e set e." + field + " = :value where e.id = :id")
            .setParameter("value", value).setParameter("id", id).executeUpdate();
        entityManager.clear();
    }

    private TossPaymentResponse tossPayment(Payment payment, String status) {
        return new TossPaymentResponse(payment.getPaymentKey(), payment.getOrderId(), status, 2800, APPROVED_AT);
    }

    private ResultActions refund(Payment payment) throws Exception {
        return mvc.perform(login(post(URL + "/{id}/refund", payment.getId())).with(csrf()));
    }

    private LocalDate startGrace() {
        Integer id = subscriptionService.prepareSubscription(me.getId()).getId();
        subscriptionService.activateSubscription(id, LocalDateTime.now().minusMonths(1));
        paymentMethodRepository.save(new PaymentMethod(me, "customer-grace", "billing-grace", "11", "4330****123*"));
        subscriptionService.startGracePeriod(id);
        entityManager.flush();
        return subscription().getNextPaymentDate();
    }

    private ResultActions payManually() throws Exception {
        return mvc.perform(login(post(URL + "/manual")).with(csrf()));
    }

    // 카드 등록 후 결제 요청
    private ResultActions request(String authKey) throws Exception {
        ResultActions card = registerCard(authKey);
        return card.andReturn().getResponse().getStatus() == 201 ? requestPayment() : card;
    }

    private ResultActions requestPayment() throws Exception {
        return mvc.perform(login(post(URL)).with(csrf()));
    }

    private ResultActions registerCard(String authKey) throws Exception {
        return mvc.perform(login(post(URL + "/card")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
            {"authKey": "%s", "customerKey": "%s"}
            """.formatted(authKey, UUID.randomUUID())));
    }

    private ResultActions confirm(Integer paymentId) throws Exception {
        return mvc.perform(login(post(URL + "/{id}/confirm", paymentId)).with(csrf()));
    }

    private MockHttpServletRequestBuilder login(MockHttpServletRequestBuilder builder) {
        return builder.session(session);
    }

    private MockHttpSession loginSession(User user) throws Exception {
        return (MockHttpSession) mvc.perform(post("/auth/login").with(csrf())
                .param("loginId", user.getLoginId()).param("password", password))
            .andReturn().getRequest().getSession(false);
    }

    private Subscription subscription() {
        return subscriptionRepository.findByUser_Id(me.getId()).orElseThrow();
    }

    private Payment payment() {
        return paymentRepository
            .findFirstBySubscription_IdAndStatusOrderByIdDesc(subscription().getId(), PaymentStatus.READY)
            .orElseThrow();
    }

    private long historyCount(Payment payment, PaymentStatus status) {
        return entityManager.createQuery(
                "select count(h) from PaymentHistory h where h.payment = :payment and h.status = :status", Long.class)
            .setParameter("payment", payment).setParameter("status", status).getSingleResult();
    }

    private User createUser() {
        String id = "pay" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(new User(id, passwordEncoder.encode(password), id + "@example.test", id, SignupType.NORMAL));
    }
}
