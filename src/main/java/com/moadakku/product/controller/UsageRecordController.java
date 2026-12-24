package com.moadakku.product.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.dto.UsageRecordRequestDto;
import com.moadakku.product.dto.UsageRecordResponseDto;
import com.moadakku.product.dto.UsageSummaryResponseDto;
import com.moadakku.product.service.UsageRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 문구 사용 기록 API
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class UsageRecordController {

    private final UsageRecordService usageRecordService;

    // 사용 기록 저장
    @PostMapping("/product-uses")
    @ResponseStatus(HttpStatus.CREATED)
    public UsageRecordResponseDto createUsageRecord(@AuthenticationPrincipal UserPrincipal user,
                                                    @Valid @RequestBody UsageRecordRequestDto request) {
        return usageRecordService.createUsageRecord(user.getUserId(), request);
    }

    // 문구 하나의 누적 사용 횟수와 마지막 사용일
    @GetMapping("/product/{userProductId}/usage-summary")
    public UsageSummaryResponseDto getUsageSummary(@AuthenticationPrincipal UserPrincipal user,
                                                   @PathVariable Integer userProductId) {
        return usageRecordService.getUsageSummary(user.getUserId(), userProductId);
    }
}
