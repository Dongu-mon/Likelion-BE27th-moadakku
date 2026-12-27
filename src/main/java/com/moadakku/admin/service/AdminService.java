
package com.moadakku.admin.service;


import com.moadakku.admin.dto.*;
import com.moadakku.admin.enums.AutoTagTargetType;
import com.moadakku.color.entity.Color;
import com.moadakku.post.service.PostService;
import com.moadakku.product.entity.Product;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.service.ProductService;
import com.moadakku.product.service.ProductTagService;
import com.moadakku.theme.entity.Theme;
import com.moadakku.user.entity.User;
import com.moadakku.user.service.UserService;
import com.moadakku.user.enums.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
public class AdminService{

    private final UserService userService;
    private final PostService postService;
    private final ProductService productService;
    private final ProductTagService productTagService;

    public AdminDashboardResponse getDashboard() {
        long totalUsers = userService.countUsersExcludingWithdrawn();
        long todaySignups = userService.countSignupsSince(LocalDate.now().atStartOfDay());
        long totalPosts = postService.countPosts();
        long activeSubscribers = 0; // TODO: 구독 기능 구현 후 연결 (2차)

        return new AdminDashboardResponse(totalUsers, todaySignups, totalPosts, activeSubscribers);
    }

    public Page<AdminUserResponse> getUsers(String keyword, String status, int page, int size) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "createdAt")   // 최근 가입 순
        );

        return userService
            .searchUsers(normalizeKeyword(keyword), parseStatus(status), pageable)
            .map(AdminUserResponse::from);   // Page<User> → Page<AdminUserResponse>
    }

    // 검색 키워드 - 공백만 있거나 빈 값이면 null, 검색 조건에서 제외
    private String normalizeKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.trim() : null;
    }

    // 회원 상태 필터링 - enum. 비었거나 잘못된 값이면 null(전체)
    private UserStatus parseStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        try {
            return UserStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // 회원 상태 변경
    public AdminUserStatusResponse changeUserStatus(Integer userId, String status) {
        UserStatus newStatus = parseStatus(status);

        if (newStatus == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "상태 값이 올바르지 않습니다.");
        }

        User user = userService.changeStatusByAdmin(userId, newStatus);
        return new AdminUserStatusResponse(user.getId(), user.getStatus().name());
    }

    //관리자 상품 조회
    public Page<AdminProductResponse> getProducts(String keyword, String category, int page, int size) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))   // 최근 등록 순
        );
        Page<Product> products = productService.searchPublicProducts(
            normalizeKeyword(keyword), parseCategory(category), pageable);

        // 이 페이지 상품들의 색상/테마를 한 번에 조회 (N+1 방지)
        List<Integer> ids = products.getContent().stream().map(Product::getId).toList();
        Map<Integer, List<String>> colors = ids.isEmpty() ? Map.of() : productService.getColorNames(ids);
        Map<Integer, List<String>> themes = ids.isEmpty() ? Map.of() : productService.getThemeNames(ids);

        return products.map(p -> AdminProductResponse.from(
            p,
            colors.getOrDefault(p.getId(), List.of()),
            themes.getOrDefault(p.getId(), List.of())));
    }

    // 문구 종류 필터 - 비었거나 잘못된 값이면 null(전체)
    private ProductCategory parseCategory(String category) {
        if (!StringUtils.hasText(category)) {
            return null;
        }
        try {
            return ProductCategory.valueOf(category);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // 관리자 상품 등록
    public AdminProductResponse createProduct(AdminProductCreateRequest request, Integer adminId) {
        Product product = productService.createAdminProduct(
            request.name().strip(), request.artistName().strip(),
            request.category(), request.image(), adminId);
        return AdminProductResponse.from(product, List.of(), List.of());   // 등록 직후엔 색상·테마 없음
    }

    // 상품 상세
    public AdminProductResponse getProduct(Integer productId) {
        Product product = productService.getAdminProduct(productId);
        List<Integer> ids = List.of(productId);
        return AdminProductResponse.from(product,
            productService.getColorNames(ids).getOrDefault(productId, List.of()),
            productService.getThemeNames(ids).getOrDefault(productId, List.of()));
    }

    // 상품 수정
    public AdminProductResponse updateProduct(Integer productId, AdminProductUpdateRequest request) {
        productService.updateAdminProduct(productId,
            request.name().strip(), request.artistName().strip(), request.category(), request.image());
        return getProduct(productId);
    }

    // 상품 삭제(숨김)
    public void deleteProduct(Integer productId) {
        productService.hideAdminProduct(productId);
    }


    public AutoTagResponse getAutoTags(AutoTagTargetType targetType, Integer targetId) {
        requireProductTarget(targetType);
        return new AutoTagResponse(targetType, targetId,
            productTagService.getColorTags(targetId), productTagService.getThemeTags(targetId));
    }

    //태그 검수 결과 업데이트
    public AutoTagResponse updateAutoTags(AutoTagTargetType targetType, Integer targetId,
                                          AutoTagUpdateRequest request) {
        requireProductTarget(targetType);
        productTagService.replaceTags(targetId, request.colors(), request.themeIds());
        return getAutoTags(targetType, targetId);   // 저장된 결과(isAi 포함)를 다시 조회해서 응답
    }

    public List<Color> getColorOptions() {
        return productTagService.getColorOptions();
    }

    public List<Theme> getThemeOptions() {
        return productTagService.getThemeOptions();
    }

    // 작품 사진(POST_IMAGE)은 image_color·image_theme 엔티티 구현 후 연결
    private void requireProductTarget(AutoTagTargetType targetType) {
        if (targetType != AutoTagTargetType.PRODUCT) {
            throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED, "작품 사진 검수는 아직 준비 중이에요.");
        }
    }


}
