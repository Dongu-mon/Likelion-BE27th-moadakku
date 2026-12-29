package com.moadakku.admin.service;

import com.moadakku.admin.dto.AdminPaymentResponse;
import com.moadakku.admin.dto.AdminSubscriptionHistoryResponse;
import com.moadakku.admin.dto.AdminSubscriptionResponse;
import com.moadakku.payment.enums.PaymentStatus;
import com.moadakku.payment.repository.PaymentRepository;
import com.moadakku.subscription.enums.SubscriptionStatus;
import com.moadakku.subscription.repository.SubscriptionHistoryRepository;
import com.moadakku.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

// 관리자 결제·구독 내역 (SCR-ADMIN-005). 조회만 하고, 변경 기능은 별도 합의 전까지 두지 않는다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminBillingService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionHistoryRepository subscriptionHistoryRepository;
    private final PaymentRepository paymentRepository;

    public Page<AdminSubscriptionResponse> getSubscriptions(String status, Integer userId, String keyword,
                                                            int page, int size) {
        return subscriptionRepository.searchForAdmin(
                parse(SubscriptionStatus.class, status), userId, normalize(keyword), pageable(page, size))
            .map(AdminSubscriptionResponse::from);
    }

    public AdminSubscriptionResponse getSubscription(Integer subscriptionId) {
        return subscriptionRepository.findById(subscriptionId)
            .map(AdminSubscriptionResponse::from)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "구독 내역을 찾을 수 없어요."));
    }

    // 구독 상태 변경 이력. 시작·해지 예약·유예·만료가 일어난 순서대로 나온다
    public List<AdminSubscriptionHistoryResponse> getSubscriptionHistories(Integer subscriptionId) {
        return subscriptionHistoryRepository.findAllBySubscription_IdOrderByIdAsc(subscriptionId).stream()
            .map(AdminSubscriptionHistoryResponse::from)
            .toList();
    }

    public Page<AdminPaymentResponse> getPayments(String status, Integer subscriptionId, Integer userId,
                                                  String keyword, LocalDate from, LocalDate to,
                                                  int page, int size) {
        return paymentRepository.searchForAdmin(parse(PaymentStatus.class, status), subscriptionId, userId,
                normalize(keyword), from, to, pageable(page, size))
            .map(AdminPaymentResponse::from);
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "id"));
    }

    private String normalize(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.strip() : null;
    }

    // 비었거나 잘못된 상태 값이면 null(전체)
    private <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
