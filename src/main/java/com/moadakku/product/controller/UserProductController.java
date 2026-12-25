package com.moadakku.product.controller;

import com.moadakku.comment.dto.PageResponseDto;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.dto.ProductOwnershipResponseDto;
import com.moadakku.product.dto.SleepSettingDto;
import com.moadakku.product.dto.UsageRecordRequestDto;
import com.moadakku.product.dto.UsageRecordResponseDto;
import com.moadakku.product.dto.UsageSummaryResponseDto;
import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.dto.UserProductRequestDto;
import com.moadakku.product.dto.UserProductResponseDto;
import com.moadakku.product.dto.UserProductStatusRequestDto;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.service.ProductService;
import com.moadakku.product.service.SleepProductService;
import com.moadakku.product.service.UsageRecordService;
import com.moadakku.product.service.UserProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 내 문구함, 사용 기록, 잠자는 문구 설정 API
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class UserProductController {

    private final ProductService productService;
    private final UserProductService userProductService;
    private final UsageRecordService usageRecordService;
    private final SleepProductService sleepProductService;

    // 내 문구함 목록. 조건을 보내지 않으면 삭제한 문구를 뺀 전체를 돌려준다
    @GetMapping("/product")
    public PageResponseDto<UserProductItemResponseDto> getUserProducts(@AuthenticationPrincipal UserPrincipal user,
                                                                       @RequestParam(defaultValue = "") String keyword,
                                                                       @RequestParam(required = false) ProductCategory category,
                                                                       @RequestParam(required = false) Integer colorId,
                                                                       @RequestParam(required = false) Integer themeId,
                                                                       @RequestParam(required = false) UserProductStatus status,
                                                                       @RequestParam(defaultValue = "0") int page,
                                                                       @RequestParam(defaultValue = "20") int size) {
        return PageResponseDto.from(productService.getUserProducts(
            user.getUserId(), status, keyword, category, colorId, themeId, page, size));
    }

    // 문구 보유 여부
    @GetMapping("/product/ownership")
    public ProductOwnershipResponseDto getOwnership(@AuthenticationPrincipal UserPrincipal user,
                                                    @RequestParam Integer productId) {
        return ProductOwnershipResponseDto.from(productService.getProduct(productId, user.getUserId()));
    }

    // 검색한 문구를 내 문구함에 담기
    @PostMapping("/product/from-catalog")
    @ResponseStatus(HttpStatus.CREATED)
    public UserProductResponseDto addUserProduct(@AuthenticationPrincipal UserPrincipal user,
                                                 @Valid @RequestBody UserProductRequestDto request) {
        return userProductService.addUserProduct(user.getUserId(), request.productId(), request.status());
    }

    // 문구 상태 변경
    @PatchMapping("/product/{userProductId}/status")
    public UserProductResponseDto changeStatus(@AuthenticationPrincipal UserPrincipal user,
                                               @PathVariable Integer userProductId,
                                               @Valid @RequestBody UserProductStatusRequestDto request) {
        return userProductService.changeStatus(user.getUserId(), userProductId, request.status());
    }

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

    // 잠자는 문구 추천 설정 조회
    @GetMapping("/idle-recommendation-settings")
    public SleepSettingDto getSleepSetting(@AuthenticationPrincipal UserPrincipal user) {
        return sleepProductService.getSetting(user.getUserId());
    }

    // 잠자는 문구 추천 설정 저장
    @PutMapping("/idle-recommendation-settings")
    public SleepSettingDto updateSleepSetting(@AuthenticationPrincipal UserPrincipal user,
                                              @Valid @RequestBody SleepSettingDto request) {
        return sleepProductService.updateSetting(user.getUserId(), request);
    }
}
