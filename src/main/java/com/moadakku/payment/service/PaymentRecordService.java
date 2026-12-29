package com.moadakku.payment.service;

import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.event.NotificationEvent;
import com.moadakku.payment.dto.PaymentCardDto;
import com.moadakku.payment.dto.PaymentCharge;
import com.moadakku.payment.dto.PaymentReceiptDto;
import com.moadakku.payment.dto.PaymentRefundTarget;
import com.moadakku.payment.dto.RefundGuideDto;
import com.moadakku.payment.dto.SubscriptionPaymentConfirmResponseDto;
import com.moadakku.payment.dto.SubscriptionPaymentHistoryDto;
import com.moadakku.payment.dto.SubscriptionPaymentResponseDto;
import com.moadakku.payment.dto.SubscriptionRefundResponseDto;
import com.moadakku.payment.dto.TossBillingKeyResponse;
import com.moadakku.payment.dto.TossPaymentResponse;
import com.moadakku.payment.entity.Payment;
import com.moadakku.payment.entity.PaymentHistory;
import com.moadakku.payment.entity.PaymentMethod;
import com.moadakku.payment.enums.PaymentMethodStatus;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.payment.repository.PaymentHistoryRepository;
import com.moadakku.payment.repository.PaymentMethodRepository;
import com.moadakku.payment.repository.PaymentRepository;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.subscription.repository.SubscriptionRepository;
import com.moadakku.subscription.service.SubscriptionService;
import com.moadakku.user.enums.UserStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

// 결제의 DB 저장만 담당
@Service
@Transactional(readOnly = true)
public class PaymentRecordService {

    // 모꾸 플러스 월 이용료.
    public static final int PLUS_PRICE = 2800;

    // 결제 승인 후 환불할 수 있는 시간
    private static final int REFUND_HOURS = 6;

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    // 자동 결제를 시도하는 시각
    private static final List<Integer> BILLING_HOURS = List.of(10, 12, 14);
    private static final DateTimeFormatter NEXT_ATTEMPT_FORMAT = DateTimeFormatter.ofPattern("M월 d일 H시");

    private final PaymentRepository paymentRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionService subscriptionService;
    private final ApplicationEventPublisher eventPublisher;

    public PaymentRecordService(PaymentRepository paymentRepository,
                                PaymentMethodRepository paymentMethodRepository,
                                PaymentHistoryRepository paymentHistoryRepository,
                                SubscriptionRepository subscriptionRepository,
                                SubscriptionService subscriptionService,
                                ApplicationEventPublisher eventPublisher) {
        this.paymentRepository = paymentRepository;
        this.paymentMethodRepository = paymentMethodRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionService = subscriptionService;
        this.eventPublisher = eventPublisher;
    }


    @Transactional
    public Optional<PaymentCharge> checkSubscribable(Integer userId) {
        Subscription subscription = prepareSubscription(userId);
        return findReadyPayment(subscription).map(PaymentCharge::from);
    }


    @Transactional
    public PaymentCardDto saveCard(Integer userId, TossBillingKeyResponse billing) {
        Subscription subscription = prepareSubscription(userId);
        checkNoReadyPayment(subscription);
        return PaymentCardDto.from(replaceCard(subscription, billing));
    }


    // 등록된 결제 수단
    public Optional<PaymentCardDto> findCard(Integer userId) {
        return findActiveCard(userId).map(PaymentCardDto::from);
    }


    // 결제 완료 화면용. 구독 중인 내 결제만 조회
    public Optional<PaymentReceiptDto> findReceipt(Integer userId, Integer paymentId) {
        return paymentRepository.findByIdAndSubscription_User_Id(paymentId, userId)
            .filter(payment -> payment.getStatus() == PaymentStatus.PAID)
            .filter(payment -> payment.getSubscription().getStatus() == SubscriptionStatus.ACTIVE)
            .map(PaymentReceiptDto::from);
    }


    @Transactional
    public SubscriptionPaymentResponseDto createFirstPayment(Integer userId) {

        Subscription subscription = prepareSubscription(userId);
        checkNoReadyPayment(subscription);

        PaymentMethod card = findActiveCard(userId).orElseThrow(() -> conflict("등록된 카드가 없습니다."));
        String orderId = UUID.randomUUID().toString();
        LocalDate today = LocalDate.now(SEOUL);


        Payment payment = paymentRepository.findBySubscription_IdAndBillingDate(subscription.getId(), today)
            .orElse(null);
        if (payment == null) {
            payment = paymentRepository.save(new Payment(subscription, card, orderId, PLUS_PRICE, today));
        } else if (payment.getStatus() == PaymentStatus.FAILED) {
            payment.retry(card, orderId);
        } else {
            throw conflict("오늘은 이미 처리된 결제가 있습니다.");
        }
        return SubscriptionPaymentResponseDto.from(payment);
    }


    public PaymentCharge getCharge(Integer userId, Integer paymentId) {
        return PaymentCharge.from(getMyPayment(userId, paymentId));
    }


    public SubscriptionPaymentConfirmResponseDto getResult(Integer userId, Integer paymentId) {
        return SubscriptionPaymentConfirmResponseDto.from(getMyPayment(userId, paymentId));
    }


    @Transactional
    public SubscriptionPaymentConfirmResponseDto completePayment(Integer paymentId, TossPaymentResponse approved) {
        Payment payment = getPaymentForUpdate(paymentId);


        if (payment.getStatus() == PaymentStatus.PAID && approved.paymentKey().equals(payment.getPaymentKey())) {
            return SubscriptionPaymentConfirmResponseDto.from(payment);
        }
        if (!isWaiting(payment, approved.orderId())) {
            throw conflict("이미 처리된 결제입니다.");
        }

        payment.approve(approved.paymentKey(), approved.approvedAtInSeoul());
        paymentHistoryRepository.save(new PaymentHistory(payment));

        Subscription subscription = getSubscriptionForUpdate(payment.getSubscription().getId());
        if (payment.getBillingDate().equals(subscription.getNextPaymentDate())) {

            subscriptionService.renewSubscription(subscription.getId());
        } else {
            subscriptionService.activateSubscription(subscription.getId(), payment.getApprovedAt());
        }
        return SubscriptionPaymentConfirmResponseDto.from(payment);
    }


    @Transactional
    public void failPayment(Integer paymentId, String orderId, String reason, String failCode) {
        Payment payment = getPaymentForUpdate(paymentId);
        if (!isWaiting(payment, orderId)) {
            return;
        }
        payment.fail();
        paymentHistoryRepository.save(new PaymentHistory(payment, reason, failCode));
    }


    public Integer getGraceSubscriptionId(Integer userId, LocalDateTime now) {
        return subscriptionRepository.findByUser_Id(userId)
            .filter(subscription -> subscription.getStatus() == SubscriptionStatus.GRACE)
            .filter(subscription -> subscription.getGraceEndAt().isAfter(now))
            .map(Subscription::getId)
            .orElseThrow(() -> conflict("결제 유예 중일 때만 직접 결제할 수 있습니다."));
    }


    // 유예 기간이 끝난 구독이면 만료한다. 기간이 남았거나 이미 다른 상태면 아무것도 하지 않는다
    public void expireIfOverdue(Integer subscriptionId, LocalDateTime now) {
        subscriptionService.expireOverdueSubscription(subscriptionId, now);
    }

    // 결과를 모르는 결제. 정기결제뿐 아니라 첫 결제도 찾는다
    public Optional<PaymentCharge> findUnfinishedPayment(Integer subscriptionId) {
        return paymentRepository
            .findFirstBySubscription_IdAndStatusOrderByIdDesc(subscriptionId, PaymentStatus.READY)
            .map(PaymentCharge::from);
    }


    @Transactional
    public Optional<PaymentCharge> startRenewal(Integer subscriptionId, LocalDateTime now) {

        Subscription subscription = getSubscriptionForUpdate(subscriptionId);
        if (!isRenewalDue(subscription, now)) {
            return Optional.empty();
        }

        PaymentMethod card = findActiveCard(subscription.getUser().getId())
            .orElseThrow(() -> conflict("등록된 카드가 없습니다."));
        String orderId = UUID.randomUUID().toString();
        LocalDate billingDate = subscription.getNextPaymentDate();


        Payment payment = paymentRepository.findBySubscription_IdAndBillingDate(subscriptionId, billingDate)
            .orElse(null);
        if (payment == null) {
            payment = paymentRepository.save(new Payment(subscription, card, orderId, PLUS_PRICE, billingDate));
        } else if (payment.getStatus() == PaymentStatus.FAILED) {
            payment.retry(card, orderId);
        } else if (payment.getStatus() == PaymentStatus.READY) {
            return Optional.empty();   // 다른 곳에서 결제하는 중
        } else {
            throw conflict("이미 처리된 결제일입니다.");
        }
        return Optional.of(PaymentCharge.from(payment));
    }


    @Transactional
    public void startGrace(Integer subscriptionId, Integer paymentId, String reason, LocalDateTime now) {
        subscriptionService.startGracePeriod(subscriptionId);

        Subscription subscription = getSubscriptionForUpdate(subscriptionId);
        if (subscription.getStatus() != SubscriptionStatus.GRACE) {
            return;
        }
        String next = findNextAttempt(now, subscription.getGraceEndAt())
            .map(time -> time.format(NEXT_ATTEMPT_FORMAT) + "에 다시 시도할게요.")
            .orElse("오늘까지 결제되지 않으면 구독이 종료돼요.");
        eventPublisher.publishEvent(new NotificationEvent(
            subscription.getUser().getId(), null, NotificationTypeCode.PAYMENT_FAIL, paymentId,
            "모꾸 플러스 결제에 실패했어요. " + next + (reason == null ? "" : " (사유: " + reason + ")")));
    }


    public PaymentRefundTarget getRefundTarget(Integer userId, Integer paymentId, LocalDateTime now) {
        Payment payment = getMyPayment(userId, paymentId);
        findRefundDenyReason(payment, now).ifPresent(reason -> {
            throw conflict(reason);
        });
        return PaymentRefundTarget.from(payment);
    }


    public Optional<RefundGuideDto> findRefundGuide(Integer subscriptionId, LocalDateTime now) {
        return paymentRepository
            .findFirstBySubscription_IdAndStatusOrderByIdDesc(subscriptionId, PaymentStatus.PAID)
            .map(payment -> new RefundGuideDto(payment.getId(), findRefundDenyReason(payment, now).orElse(null)));
    }


    @Transactional
    public SubscriptionRefundResponseDto completeRefund(Integer paymentId, String reason) {
        Payment payment = getPaymentForUpdate(paymentId);
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return paymentHistoryRepository
                .findFirstByPayment_IdAndStatusOrderByIdDesc(paymentId, PaymentStatus.REFUNDED)
                .map(SubscriptionRefundResponseDto::from)
                .orElseThrow(this::notFound);
        }

        payment.refund();
        PaymentHistory refund = paymentHistoryRepository.save(new PaymentHistory(payment, reason, null));

        Subscription subscription = payment.getSubscription();
        subscriptionService.expireSubscription(subscription.getId());

        eventPublisher.publishEvent(new NotificationEvent(
            subscription.getUser().getId(), null, NotificationTypeCode.REFUND, paymentId,
            String.format("%,d원이 환불되었어요. 모꾸 플러스 이용은 바로 종료돼요.", payment.getAmount())));
        return SubscriptionRefundResponseDto.from(refund);
    }


    // 내 결제·환불 내역 (최신순, 실패한 결제는 제외)
    public Page<SubscriptionPaymentHistoryDto> getPayments(Integer userId, int page, int size, LocalDateTime now) {
        Page<Payment> payments = paymentRepository.findBySubscription_User_IdAndStatusIn(
            userId, List.of(PaymentStatus.PAID, PaymentStatus.REFUNDED),
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "approvedAt", "id")));

        Map<Integer, LocalDateTime> refundedAts = paymentHistoryRepository
            .findByPaymentInAndStatus(payments.getContent(), PaymentStatus.REFUNDED).stream()
            .collect(Collectors.toMap(refund -> refund.getPayment().getId(), PaymentHistory::getCreatedAt));

        return payments.map(payment -> SubscriptionPaymentHistoryDto.from(
            payment, refundedAts.get(payment.getId()), findRefundDenyReason(payment, now).isEmpty()));
    }


    private Subscription prepareSubscription(Integer userId) {
        Subscription subscription = subscriptionService.prepareSubscription(userId);
        boolean refundedToday = paymentHistoryRepository
            .existsByPayment_Subscription_IdAndStatusAndCreatedAtGreaterThanEqual(
                subscription.getId(), PaymentStatus.REFUNDED, LocalDate.now(SEOUL).atStartOfDay());
        if (refundedToday) {
            throw conflict("환불한 날에는 다시 구독할 수 없습니다. 내일 다시 시도해 주세요.");
        }
        return subscription;
    }

    // 환불할 수 없는 사유 (환불할 수 있으면 빈 값)
    private Optional<String> findRefundDenyReason(Payment payment, LocalDateTime now) {
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return Optional.of("이미 환불한 결제입니다.");
        }
        if (payment.getStatus() != PaymentStatus.PAID) {
            return Optional.of("결제가 완료되지 않아 환불할 수 없습니다.");
        }
        if (now.isAfter(payment.getApprovedAt().plusHours(REFUND_HOURS))) {
            return Optional.of("결제 후 6시간이 지나 환불할 수 없습니다.");
        }
        if (payment.getSubscription().getFirstUsedAt() != null) {
            return Optional.of("모꾸 플러스 기능을 사용해 환불할 수 없습니다.");
        }
        return Optional.empty();
    }

    private boolean isRenewalDue(Subscription subscription, LocalDateTime now) {
        if (subscription.getUser().getStatus() == UserStatus.WITHDRAWN) {
            return false;
        }
        return switch (subscription.getStatus()) {
            case ACTIVE -> !subscription.getNextPaymentDate().isAfter(now.toLocalDate());
            case GRACE -> subscription.getGraceEndAt().isAfter(now);
            default -> false;
        };
    }


    private Optional<LocalDateTime> findNextAttempt(LocalDateTime now, LocalDateTime graceEndAt) {
        LocalDate today = now.toLocalDate();
        return BILLING_HOURS.stream()
            .map(hour -> today.atTime(hour, 0))
            .filter(time -> time.isAfter(now))
            .findFirst()
            .or(() -> Optional.of(today.plusDays(1).atTime(BILLING_HOURS.getFirst(), 0)))
            .filter(time -> time.isBefore(graceEndAt));
    }

    private Optional<Payment> findReadyPayment(Subscription subscription) {
        return paymentRepository.findFirstBySubscription_IdAndStatusOrderByIdDesc(
            subscription.getId(), PaymentStatus.READY);
    }


    private void checkNoReadyPayment(Subscription subscription) {
        if (findReadyPayment(subscription).isPresent()) {
            throw conflict("이미 진행 중인 결제가 있습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    private Optional<PaymentMethod> findActiveCard(Integer userId) {
        return paymentMethodRepository.findByUser_IdAndStatus(userId, PaymentMethodStatus.ACTIVE);
    }

    private PaymentMethod replaceCard(Subscription subscription, TossBillingKeyResponse billing) {
        findActiveCard(subscription.getUser().getId()).ifPresent(PaymentMethod::deactivate);

        TossBillingKeyResponse.Card card = billing.card();
        return paymentMethodRepository.save(new PaymentMethod(
            subscription.getUser(), billing.customerKey(), billing.billingKey(),
            card == null ? null : card.issuerCode(),   // 카드사 이름이 아니라 토스 카드사 코드
            card == null ? null : card.number()));
    }

    private boolean isWaiting(Payment payment, String orderId) {
        return payment.getStatus() == PaymentStatus.READY && payment.getOrderId().equals(orderId);
    }


    private Payment getMyPayment(Integer userId, Integer paymentId) {
        return paymentRepository.findByIdAndSubscription_User_Id(paymentId, userId)
            .orElseThrow(this::notFound);
    }

    private Payment getPaymentForUpdate(Integer paymentId) {
        return paymentRepository.findByIdForUpdate(paymentId).orElseThrow(this::notFound);
    }

    private Subscription getSubscriptionForUpdate(Integer subscriptionId) {
        return subscriptionRepository.findByIdForUpdate(subscriptionId).orElseThrow(this::notFound);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "결제가 존재하지 않습니다.");
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
