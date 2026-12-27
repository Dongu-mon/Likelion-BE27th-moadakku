package com.moadakku.product.service;

import com.moadakku.product.dto.UsageRecordRequestDto;
import com.moadakku.product.dto.UsageRecordResponseDto;
import com.moadakku.product.dto.UsageSummaryResponseDto;
import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.entity.UsageRecord;
import com.moadakku.product.entity.UsageRecordProduct;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.repository.UsageRecordProductRepository;
import com.moadakku.product.repository.UsageRecordRepository;
import com.moadakku.product.repository.UserProductRepository;
import com.moadakku.reco.service.RecoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

// 문구 사용 기록 저장과 사용 이력 조회
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsageRecordService {

    private final UsageRecordRepository usageRecordRepository;
    private final UsageRecordProductRepository usageRecordProductRepository;
    private final UserProductRepository userProductRepository;
    private final RecoService recoService;

    // 사용 기록에 고를 수 있는 문구. 보유 중인 내 문구만 나온다
    public List<UserProductItemResponseDto> getSelectableProducts(Integer userId) {
        return userProductRepository.findItems(userId, UserProductStatus.ACTIVE);
    }

    // 사용 기록 저장. 고른 문구의 사용 횟수와 마지막 사용일도 함께 바꾼다
    @Transactional
    public UsageRecordResponseDto createUsageRecord(Integer userId, UsageRecordRequestDto request) {
        List<Integer> userProductIds = request.itemIds().stream().distinct().toList();

        // 추천 조합을 붙였다면 내 조합인지 먼저 확인한다 (아니면 404)
        if (request.combinationId() != null) {
            recoService.getCombinationForUsage(userId, request.combinationId());
        }

        // 보유 중인 내 문구만 바뀐다. 바뀐 수가 고른 수보다 적으면 고를 수 없는 문구가 섞인 것이라 모두 취소한다
        int updatedCount = userProductRepository.addUsage(
            userId, UserProductStatus.ACTIVE, userProductIds, request.usedDate());
        if (updatedCount != userProductIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "보유 중인 내 문구만 기록할 수 있습니다.");
        }

        UsageRecord usageRecord = usageRecordRepository.save(new UsageRecord(userId, request.usedDate(), request.combinationId()));
        usageRecordProductRepository.saveAll(userProductIds.stream()
            .map(userProductId -> new UsageRecordProduct(usageRecord.getId(), userProductId))
            .toList());

        return new UsageRecordResponseDto(usageRecord.getId(), usageRecord.getUsedDate(),
            userProductIds.stream().map(UsageRecordResponseDto.Item::new).toList());
    }

    // 문구 하나의 누적 사용 횟수와 마지막 사용일
    public UsageSummaryResponseDto getUsageSummary(Integer userId, Integer userProductId) {
        return userProductRepository.findByIdAndUserId(userProductId, userId)
            .filter(userProduct -> userProduct.getStatus() != UserProductStatus.DELETED)
            .map(userProduct -> new UsageSummaryResponseDto(
                userProduct.getUsageCount(), userProduct.getLastUsedDate()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "내 문구함에 없는 문구입니다."));
    }
}
