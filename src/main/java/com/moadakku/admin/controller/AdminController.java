
package com.moadakku.admin.controller;

import com.moadakku.admin.service.AdminBillingService;
import com.moadakku.admin.service.AdminService;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.report.enums.ReportStatus;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.admin.service.AdminReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;
    private final AdminReportService adminReportService;
    private final AdminBillingService adminBillingService;

    // 결제·구독 내역 (SCR-ADMIN-005): 구독 탭
    @GetMapping("/subscriptions")
    public String getSubscriptions(@RequestParam(required = false) String status,
                                   @RequestParam(required = false) String keyword,
                                   @RequestParam(defaultValue = "0") int page,
                                   Model model) {
        model.addAttribute("subscriptions", adminBillingService.getSubscriptions(status, null, keyword, page, 20));
        model.addAttribute("status", status);
        model.addAttribute("keyword", keyword);
        return "admin/subscriptions";
    }

    // 회원 한 명의 구독 상태 이력과 결제 내역
    @GetMapping("/subscriptions/{subscriptionId}")
    public String getSubscription(@PathVariable Integer subscriptionId, Model model) {
        model.addAttribute("subscription", adminBillingService.getSubscription(subscriptionId));
        model.addAttribute("histories", adminBillingService.getSubscriptionHistories(subscriptionId));
        model.addAttribute("payments",
            adminBillingService.getPayments(null, subscriptionId, null, null, null, null, 0, 100).getContent());
        return "admin/subscription-detail";
    }

    // 결제·구독 내역: 결제 탭. 기간은 결제일 기준
    @GetMapping("/payments")
    public String getPayments(@RequestParam(required = false) String status,
                              @RequestParam(required = false) String keyword,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                              @RequestParam(defaultValue = "0") int page,
                              Model model) {
        model.addAttribute("payments", adminBillingService.getPayments(status, null, null, keyword, from, to, page, 20));
        model.addAttribute("status", status);
        model.addAttribute("keyword", keyword);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        return "admin/payments";
    }

    @GetMapping
    public String getDashboard(Model model) {
        model.addAttribute("dashboard", adminService.getDashboard());
        return "admin/dashboard";
    }

    @GetMapping("/users")
    public String getUsers(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Model model
    ){
        model.addAttribute("users", adminService.getUsers(keyword, status, page, size));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        return "admin/users";

    }

    // 상품 DB 탭과 등록 문구 검수 탭(source=USER)이 같은 화면을 쓴다
    @GetMapping("/products")
    public String getProducts(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String source,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Model model
    ) {
        boolean userTab = "USER".equals(source);
        model.addAttribute("products", adminService.getProducts(keyword, category, userTab ? "USER" : null, page, size));
        model.addAttribute("keyword", keyword);
        model.addAttribute("category", category);
        model.addAttribute("userTab", userTab);
        model.addAttribute("categories", ProductCategory.values());
        return "admin/products";
    }

    @GetMapping("/products/new")
    public String newProductForm(Model model) {
        model.addAttribute("categories", ProductCategory.values());
        return "admin/product-new";
    }

    @GetMapping("/products/{productId}")
    public String editProductForm(@PathVariable Integer productId, Model model) {
        model.addAttribute("product", adminService.getProduct(productId));
        model.addAttribute("categories", ProductCategory.values());
        return "admin/product-edit";
    }

    // 작품 사진 검수 목록 (SCR-ADMIN-002 작품 사진 검수 탭)
    @GetMapping("/post-images")
    public String getPostImages(@RequestParam(defaultValue = "false") boolean aiOnly,
                                @RequestParam(defaultValue = "0") int page,
                                Model model) {
        model.addAttribute("images", adminService.getPostImages(aiOnly, page));
        model.addAttribute("aiOnly", aiOnly);
        return "admin/post-images";
    }

    // 작품 사진 검수 (SCR-ADMIN-010)
    @GetMapping("/post-images/{postImageId}/tags")
    public String postImageTags(@PathVariable Integer postImageId, Model model) {
        model.addAttribute("image", adminService.getPostImage(postImageId));
        model.addAttribute("colors", adminService.getColorOptions());
        model.addAttribute("themes", adminService.getThemeOptions());
        return "admin/post-image-tags";
    }

    @GetMapping("/products/{productId}/tags")
    public String productTags(@PathVariable Integer productId, Model model) {
        model.addAttribute("product", adminService.getProduct(productId));
        model.addAttribute("colors", adminService.getColorOptions());
        model.addAttribute("themes", adminService.getThemeOptions());
        return "admin/product-tags";
    }

    //관리자 신고 처리 목록
    @GetMapping("/reports")
    public String getReports(@RequestParam(required = false) ReportTargetType targetType,
                             @RequestParam(defaultValue = "PENDING") String status,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size,
                             Model model) {
        // 없는 상태 값(status=ABC)이면 500 대신 기본값(대기)으로 보여 준다
        ReportStatus statusFilter = parseReportStatus(status);
        model.addAttribute("reports", adminReportService.getReports(targetType, statusFilter, page, size));
        model.addAttribute("targetType", targetType);
        model.addAttribute("status", statusFilter == null ? "ALL" : statusFilter.name());
        model.addAttribute("targetTypes", ReportTargetType.values());
        model.addAttribute("statuses", ReportStatus.values());
        return "admin/reports";
    }

    // 신고 검토, 처리
    @GetMapping("/reports/{reportId}")
    public String reportDetail(@PathVariable Integer reportId, Model model) {
        model.addAttribute("detail", adminReportService.getReport(reportId));
        return "admin/report-detail";
    }

    // "ALL"이면 전체(null), 없는 값이면 기본값 PENDING
    private ReportStatus parseReportStatus(String status) {
        if ("ALL".equals(status)) {
            return null;
        }
        try {
            return ReportStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            return ReportStatus.PENDING;
        }
    }



}
