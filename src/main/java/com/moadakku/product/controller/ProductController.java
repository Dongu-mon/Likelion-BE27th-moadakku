package com.moadakku.product.controller;

import com.moadakku.comment.dto.PageResponseDto;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.product.dto.ProductDetailResponseDto;
import com.moadakku.product.dto.ProductRequestDto;
import com.moadakku.product.dto.ProductResponseDto;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.exception.InvalidProductImageException;
import com.moadakku.product.service.ProductService;
import com.moadakku.reco.dto.RecoLoadDto;
import com.moadakku.reco.service.RecoService;
import com.moadakku.product.service.SleepProductService;
import com.moadakku.product.service.UsageRecordService;
import com.moadakku.product.service.UserProductService;
import com.moadakku.tag.service.TagAnalysisService;
import com.moadakku.user.service.PreferenceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.View;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

// 문구 화면(SCR-BOX-001~004, SCR-USAGE-001, SCR-SLEEP-002)과 문구 조회 API
@Controller
@RequiredArgsConstructor
public class ProductController {

    private static final int PAGE_SIZE = 20;

    private final ProductService productService;
    private final UserProductService userProductService;
    private final UsageRecordService usageRecordService;
    private final RecoService recoService;
    private final SleepProductService sleepProductService;
    private final PreferenceService preferenceService;
    private final TagAnalysisService tagAnalysisService;

    // 내 문구함
    @GetMapping("/me/product")
    public String myProducts(@AuthenticationPrincipal UserPrincipal user,
                             @RequestParam(defaultValue = "ACTIVE") UserProductStatus status,
                             @RequestParam(defaultValue = "") String keyword,
                             @RequestParam(required = false) ProductCategory category,
                             @RequestParam(required = false) Integer colorId,
                             @RequestParam(required = false) Integer themeId,
                             @RequestParam(defaultValue = "0") int page,
                             Model model) {
        Integer userId = user.getUserId();
        model.addAttribute("products", productService.getUserProducts(
            userId, status, keyword, category, colorId, themeId, Math.max(page, 0), PAGE_SIZE));
        model.addAttribute("status", status);
        model.addAttribute("activeCount", productService.countUserProducts(userId, UserProductStatus.ACTIVE));
        model.addAttribute("wishCount", productService.countUserProducts(userId, UserProductStatus.WISH));
        model.addAttribute("exhaustedCount", productService.countUserProducts(userId, UserProductStatus.EXHAUSTED));
        addOptions(model);
        return "product/my-product";
    }

    // 문구 검색. status는 등록 상태 탭(비어 있으면 전체, AVAILABLE은 등록 가능)
    @GetMapping("/products")
    public String products(@AuthenticationPrincipal UserPrincipal user,
                           @RequestParam(defaultValue = "") String status,
                           @RequestParam(defaultValue = "") String keyword,
                           @RequestParam(required = false) ProductCategory category,
                           @RequestParam(required = false) Integer colorId,
                           @RequestParam(required = false) Integer themeId,
                           @RequestParam(defaultValue = "0") int page,
                           Model model) {
        boolean available = status.equals("AVAILABLE");
        UserProductStatus userProductStatus = switch (status) {
            case "ACTIVE" -> UserProductStatus.ACTIVE;
            case "WISH" -> UserProductStatus.WISH;
            default -> null;
        };
        // 검색어는 2자 이상이어야 한다. 비어 있으면 전체 목록을 보여준다
        boolean keywordTooShort = keyword.trim().length() == 1;
        Page<ProductResponseDto> products = keywordTooShort ? Page.empty() : productService.searchProducts(
            user.getUserId(), available, userProductStatus, keyword, category, colorId, themeId,
            Math.max(page, 0), PAGE_SIZE);
        model.addAttribute("products", products);
        model.addAttribute("keywordTooShort", keywordTooShort);
        model.addAttribute("status", status);
        addOptions(model);
        return "product/search";
    }

    // 문구 직접 등록
    @GetMapping("/me/product/custom")
    public String customForm(Model model) {
        model.addAttribute("productForm", new ProductRequestDto());
        addOptions(model);
        return "product/write";
    }

    // 문구 직접 등록 저장
    @PostMapping("/me/product/custom")
    public String createProduct(@AuthenticationPrincipal UserPrincipal user,
                                @Valid @ModelAttribute("productForm") ProductRequestDto request,
                                BindingResult bindingResult,
                                Model model,
                                HttpServletRequest httpRequest,
                                HttpServletResponse response) {
        if (!bindingResult.hasErrors()) {
            try {
                userProductService.createProduct(user.getUserId(), request,
                    tagAnalysisService.getAnalyzedTags(request.getAnalysisId(), httpRequest.getSession()));
            } catch (InvalidProductImageException exception) {
                bindingResult.rejectValue("image", "invalid", exception.getMessage());
            }
        }

        // 입력값이 잘못되면 입력한 내용을 유지한 채 등록 화면을 다시 보여준다
        if (bindingResult.hasErrors()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            addOptions(model);
            return "product/write";
        }

        // 방금 등록한 문구가 보이는 탭으로 이동한다. API 명세서에 맞춰 302 대신 303을 쓴다
        httpRequest.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:/me/product?status=" + request.getStatus();
    }

    // 문구 상세
    @GetMapping("/products/{productId}")
    public String product(@AuthenticationPrincipal UserPrincipal user, @PathVariable Integer productId, Model model) {
        model.addAttribute("product", productService.getProduct(productId, user.getUserId()));
        return "product/detail";
    }

    // 사용 기록 작성. 문구 상세에서 오면 그 문구(productId)를 미리 선택한다
    @GetMapping("/me/product-uses/new")
    public String usageForm(@AuthenticationPrincipal UserPrincipal user,
                            @RequestParam(required = false) Integer productId,
                            @RequestParam(required = false) Integer combinationId,
                            @RequestParam(required = false) List<Integer> itemIds, Model model) {
        Integer userId = user.getUserId();
        model.addAttribute("products", usageRecordService.getSelectableProducts(userId));
        model.addAttribute("productId", productId);
        // 추천 화면에서 왔으면(combinationId) 그 조합을 미리 고르고, 아니면 가장 최근 조합을 "불러오기" 버튼에 연결한다
        RecoLoadDto preset = combinationId == null ? null : recoService.getCombinationForUsage(userId, combinationId);
        // 대체 문구로 바꾼 조합은 저장된 조합과 달라서 조합 ID 없이 문구만 미리 고른다
        if (preset == null && itemIds != null && !itemIds.isEmpty()) {
            preset = new RecoLoadDto(null, itemIds);
        }
        model.addAttribute("preset", preset);
        model.addAttribute("recoCombination", preset != null && preset.combinationId() != null
            ? preset : recoService.getLatestCombinationForUsage(userId));
        model.addAttribute("today", LocalDate.now());
        return "product/usage";
    }

    // 잠자는 문구 추천 설정
    @GetMapping("/recommend/sleep-setting")
    public String sleepSetting(@AuthenticationPrincipal UserPrincipal user, Model model) {
        model.addAttribute("setting", sleepProductService.getSetting(user.getUserId()));
        model.addAttribute("weekdays", DayOfWeek.values());
        return "product/sleep-setting";
    }

    // 문구 검색 API. 검색어가 없으면 전체 목록을 돌려준다
    @GetMapping("/api/products")
    @ResponseBody
    public PageResponseDto<ProductResponseDto> searchProducts(@AuthenticationPrincipal UserPrincipal user,
                                                              @RequestParam(defaultValue = "") String keyword,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        return PageResponseDto.from(productService.searchProducts(
            user.getUserId(), false, null, keyword, null, null, null, page, size));
    }

    // 문구 상세 API
    @GetMapping("/api/products/{productId}")
    @ResponseBody
    public ProductDetailResponseDto getProductInfo(@AuthenticationPrincipal UserPrincipal user,
                                                   @PathVariable Integer productId) {
        return productService.getProductInfo(productId, user.getUserId());
    }

    // 종류·색상·테마 선택 목록. 색상과 테마는 DB에 있는 목록을 쓴다
    private void addOptions(Model model) {
        model.addAttribute("categories", ProductCategory.values());
        model.addAttribute("options", preferenceService.getOptions());
    }
}
