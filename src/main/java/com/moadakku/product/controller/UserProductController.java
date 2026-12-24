package com.moadakku.product.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.dto.UserProductRequestDto;
import com.moadakku.product.dto.UserProductResponseDto;
import com.moadakku.product.dto.UserProductStatusRequestDto;
import com.moadakku.product.service.UserProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 문구 상세 화면의 버튼이 호출하는 내 문구함 API
@RestController
@RequestMapping("/api/me/product")
@RequiredArgsConstructor
public class UserProductController {

    private final UserProductService userProductService;

    // 검색한 문구를 내 문구함에 담기
    @PostMapping("/from-catalog")
    @ResponseStatus(HttpStatus.CREATED)
    public UserProductResponseDto addUserProduct(@AuthenticationPrincipal UserPrincipal user,
                                                 @Valid @RequestBody UserProductRequestDto request) {
        return userProductService.addUserProduct(user.getUserId(), request.productId(), request.status());
    }

    // 문구 상태 변경
    @PatchMapping("/{userProductId}/status")
    public UserProductResponseDto changeStatus(@AuthenticationPrincipal UserPrincipal user,
                                               @PathVariable Integer userProductId,
                                               @Valid @RequestBody UserProductStatusRequestDto request) {
        return userProductService.changeStatus(user.getUserId(), userProductId, request.status());
    }
}
