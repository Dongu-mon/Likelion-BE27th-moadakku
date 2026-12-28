
package com.moadakku.admin.service;


import com.moadakku.admin.dto.*;
import com.moadakku.admin.enums.AutoTagTargetType;
import com.moadakku.color.entity.Color;
import com.moadakku.post.entity.PostImage;
import com.moadakku.post.service.PostImageTagService;
import com.moadakku.post.service.PostService;
import com.moadakku.product.entity.Product;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.ProductSource;
import com.moadakku.product.service.ProductService;
import com.moadakku.product.service.ProductTagService;
import com.moadakku.subscription.service.SubscriptionService;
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
    private final SubscriptionService subscriptionService;
    private final PostImageTagService postImageTagService;

    public AdminDashboardResponse getDashboard() {
        long totalUsers = userService.countUsersExcludingWithdrawn();
        long todaySignups = userService.countSignupsSince(LocalDate.now().atStartOfDay());
        long totalPosts = postService.countPosts();
        long activeSubscribers = subscriptionService.countSubscribers();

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

    //관리자 상품 조회. source가 USER면 회원이 등록한 문구만 (등록 문구 검수 탭)
    public Page<AdminProductResponse> getProducts(String keyword, String category, String source, int page, int size) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))   // 최근 등록 순
        );
        Page<Product> products = productService.searchAdminProducts(
            normalizeKeyword(keyword), parseCategory(category), parseSource(source), pageable);

        // 이 페이지 상품들의 색상/테마를 한 번에 조회 (N+1 방지)
        List<Integer> ids = products.getContent().stream().map(Product::getId).toList();
        Map<Integer, List<String>> colors = ids.isEmpty() ? Map.of() : productService.getColorNames(ids);
        Map<Integer, List<String>> themes = ids.isEmpty() ? Map.of() : productService.getThemeNames(ids);

        return products.map(p -> AdminProductResponse.from(
            p,
            colors.getOrDefault(p.getId(), List.of()),
            themes.getOrDefault(p.getId(), List.of())));
    }

    // 출처 필터 - 비었거나 잘못된 값이면 null(전체)
    private ProductSource parseSource(String source) {
        if (!StringUtils.hasText(source)) {
            return null;
        }
        try {
            return ProductSource.valueOf(source);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // 작품 사진 검수 목록. aiOnly면 AI 태그가 남아 있는 사진만
    public Page<AdminPostImageResponse> getPostImages(boolean aiOnly, int page) {
        Page<PostImage> images = postImageTagService.getRepresentativeImages(aiOnly, PageRequest.of(Math.max(page, 0), 20));
        List<Integer> ids = images.getContent().stream().map(PostImage::getId).toList();
        Map<Integer, List<String>> colors = postImageTagService.getColorNames(ids);
        Map<Integer, List<String>> themes = postImageTagService.getThemeNames(ids);
        return images.map(image -> AdminPostImageResponse.from(image,
            colors.getOrDefault(image.getId(), List.of()),
            themes.getOrDefault(image.getId(), List.of())));
    }

    // 작품 사진 검수 화면의 사진 정보
    public AdminPostImageResponse getPostImage(Integer postImageId) {
        PostImage image = postImageTagService.getImage(postImageId);
        List<Integer> ids = List.of(postImageId);
        return AdminPostImageResponse.from(image,
            postImageTagService.getColorNames(ids).getOrDefault(postImageId, List.of()),
            postImageTagService.getThemeNames(ids).getOrDefault(postImageId, List.of()));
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


    // 태그 검수 대상 조회. 문구(PRODUCT)와 작품 사진(POST_IMAGE)
    public AutoTagResponse getAutoTags(AutoTagTargetType targetType, Integer targetId) {
        if (targetType == AutoTagTargetType.POST_IMAGE) {
            return new AutoTagResponse(targetType, targetId,
                postImageTagService.getColorTags(targetId), postImageTagService.getThemeTags(targetId));
        }
        return new AutoTagResponse(targetType, targetId,
            productTagService.getColorTags(targetId), productTagService.getThemeTags(targetId));
    }

    //태그 검수 결과 업데이트
    public AutoTagResponse updateAutoTags(AutoTagTargetType targetType, Integer targetId,
                                          AutoTagUpdateRequest request) {
        if (targetType == AutoTagTargetType.POST_IMAGE) {
            postImageTagService.replaceTags(targetId, request.colors(), request.themeIds());
        } else {
            productTagService.replaceTags(targetId, request.colors(), request.themeIds());
        }
        return getAutoTags(targetType, targetId);   // 저장된 결과(isAi 포함)를 다시 조회해서 응답
    }

    public List<Color> getColorOptions() {
        return productTagService.getColorOptions();
    }

    public List<Theme> getThemeOptions() {
        return productTagService.getThemeOptions();
    }



}
