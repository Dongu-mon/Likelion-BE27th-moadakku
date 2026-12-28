package com.moadakku.product.service;

import com.moadakku.user.repository.UserRepository;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.color.entity.Color;
import com.moadakku.color.repository.ColorRepository;
import com.moadakku.product.dto.*;
import com.moadakku.product.entity.Product;
import com.moadakku.product.entity.ProductColor;
import com.moadakku.product.entity.ProductTheme;
import com.moadakku.product.entity.UserProduct;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.ProductSource;
import com.moadakku.product.enums.ProductStatus;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.repository.ProductColorRepository;
import com.moadakku.product.repository.ProductRepository;
import com.moadakku.product.repository.ProductThemeRepository;
import com.moadakku.product.repository.UsageRecordProductRepository;
import com.moadakku.product.repository.UserProductRepository;
import com.moadakku.theme.entity.Theme;
import com.moadakku.theme.repository.ThemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int USAGE_HISTORY_SIZE = 5;

    private final ProductRepository productRepository;
    private final UserProductRepository userProductRepository;
    private final ProductColorRepository productColorRepository;
    private final ProductThemeRepository productThemeRepository;
    private final ColorRepository colorRepository;
    private final ThemeRepository themeRepository;
    private final UsageRecordProductRepository usageRecordProductRepository;
    private final ProductImageStorage productImageStorage;
    private final UserRepository userRepository;

    // 내 문구함 조회. status가 null이면 삭제한 문구를 뺀 전체를 찾는다
    public Page<UserProductItemResponseDto> getUserProducts(Integer userId, UserProductStatus status, String keyword,
                                                            ProductCategory category, Integer colorId, Integer themeId,
                                                            int page, int size) {
        return userProductRepository.searchUserProduct(
            userId, status, keyword.trim(), category, colorId, themeId, pageable(page, size));
    }

    // 내 문구함의 상태별 개수
    public long countUserProducts(Integer userId, UserProductStatus status) {
        return userProductRepository.countByUserIdAndStatus(userId, status);
    }

    // 전체 문구 검색. 숨긴 문구는 나오지 않는다. 검색어는 비우거나 2자 이상이어야 한다
    // available이 true면 등록 가능한 문구만, userProductStatus가 있으면 내 문구함에서 그 상태인 문구만 찾는다
    public Page<ProductResponseDto> searchProducts(Integer userId, boolean available, UserProductStatus userProductStatus,
                                                   String keyword, ProductCategory category,
                                                   Integer colorId, Integer themeId, int page, int size) {
        if (keyword.trim().length() == 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어는 2자 이상 입력해 주세요.");
        }
        return productRepository.searchProduct(
            userId, ProductStatus.ACTIVE, available, userProductStatus,
            keyword.trim(), category, colorId, themeId, pageable(page, size));
    }

    // 문구 상세 API. 숨긴 문구는 돌려주지 않는다
    public ProductDetailResponseDto getProductInfo(Integer productId, Integer userId) {
        productRepository.findById(productId).filter(Product::isSearchable).orElseThrow(this::productNotFound);
        return getProduct(productId, userId);
    }

    // 문구 상세 조회
    public ProductDetailResponseDto getProduct(Integer productId, Integer userId) {
        Product product = productRepository.findById(productId).orElseThrow(this::productNotFound);

        // 문구함에서 삭제한 문구는 없는 것으로 본다
        UserProduct userProduct = userProductRepository.findByUserIdAndProductId(userId, productId)
            .filter(found -> found.getStatus() != UserProductStatus.DELETED)
            .orElse(null);

        // 숨긴 문구는 내 문구함에 있을 때만 볼 수 있다
        if (!product.isSearchable() && userProduct == null) {
            throw productNotFound();
        }

        List<UsageHistoryResponseDto> usages = userProduct == null ? List.of()
            : usageRecordProductRepository.findHistory(userProduct.getId(), Limit.of(USAGE_HISTORY_SIZE));

        return ProductDetailResponseDto.of(
            product, userProduct, getColors(productId), getThemeNames(productId), usages, getRegisterNickname(product),
            isReportable(product, userId));
    }

    // 다른 회원이 등록해 공개 중인 문구만 신고할 수 있다 (내가 등록한 문구, 크롤링·관리자 문구는 제외)
    private boolean isReportable(Product product, Integer userId) {
        return product.isSearchable() && product.getSource() == ProductSource.USER
            && product.getRegisterId() != null && !product.getRegisterId().equals(userId);
    }

    // 회원이 등록한 문구만 등록자를 보여 준다. 탈퇴한 회원이면 닉네임 대신 안내 문구
    private String getRegisterNickname(Product product) {
        if (product.getSource() != ProductSource.USER || product.getRegisterId() == null) {
            return null;
        }
        return userRepository.findById(product.getRegisterId())
            .map(user -> user.getStatus() == UserStatus.WITHDRAWN ? "탈퇴한 회원" : user.getNickname())
            .orElse("알 수 없음");
    }

    // 문구의 색상 ID로 색상 이름을 찾아 합친다. 대표 색상이 먼저 나온다
    private List<ProductColorResponseDto> getColors(Integer productId) {
        List<ProductColor> productColors = productColorRepository.findAllByProductId(productId);
        List<Integer> colorIds = productColors.stream().map(ProductColor::getColorId).toList();
        Map<Integer, String> colorNames = colorRepository.findAllById(colorIds).stream()
            .collect(Collectors.toMap(Color::getId, Color::getName));

        return productColors.stream()
            .sorted(Comparator.comparing(ProductColor::getProductColorType)
                .thenComparing(ProductColor::getColorRatio, Comparator.reverseOrder()))
            .map(productColor -> new ProductColorResponseDto(
                colorNames.get(productColor.getColorId()), productColor.getColorRatio()))
            .toList();
    }

    // 문구의 테마 이름. 고른 순서대로 나온다
    private List<String> getThemeNames(Integer productId) {
        List<Integer> themeIds = productThemeRepository.findAllByProductId(productId).stream()
            .sorted(Comparator.comparing(ProductTheme::getId))
            .map(ProductTheme::getThemeId).toList();
        Map<Integer, String> themeNames = themeRepository.findAllById(themeIds).stream()
            .collect(Collectors.toMap(Theme::getId, Theme::getName));
        return themeIds.stream().map(themeNames::get).toList();
    }

    // 최근에 등록된 순서로 한 페이지씩 조회
    private Pageable pageable(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "page는 0 이상, size는 1~" + MAX_PAGE_SIZE + " 사이로 입력하세요.");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
    }

    private ResponseStatusException productNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "문구를 찾을 수 없습니다.");
    }

    // 관리자 상품 목록. 숨긴 문구는 제외하고, source가 있으면 그 출처의 문구만 찾는다
    public Page<Product> searchAdminProducts(String keyword, ProductCategory category, ProductSource source,
                                             Pageable pageable) {
        return productRepository.searchAdminProducts(ProductStatus.ACTIVE, source, keyword, category, pageable);
    }

    // 상품 번호별 색상 이름 목록
    public Map<Integer, List<String>> getColorNames(List<Integer> productIds) {
        return groupNames(productColorRepository.findColorNames(productIds));
    }

    // 상품 번호별 테마 이름 목록
    public Map<Integer, List<String>> getThemeNames(List<Integer> productIds) {
        return groupNames(productThemeRepository.findThemeNames(productIds));
    }

    private Map<Integer, List<String>> groupNames(List<ProductTagNameDto> rows) {
        return rows.stream().collect(Collectors.groupingBy(
            ProductTagNameDto::productId,
            Collectors.mapping(ProductTagNameDto::name, Collectors.toList())));
    }

    // 관리자 상품 직접 등록
    @Transactional
    public Product createAdminProduct(String name, String artistName, ProductCategory category,
                                      MultipartFile image, Integer adminId) {

        if (productRepository.existsByNameAndArtistNameAndSourceNotAndStatus(
            name, artistName, ProductSource.USER, ProductStatus.ACTIVE)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "같은 상품명과 작가명의 상품이 이미 있어요.");
        }

        String imageUrl = productImageStorage.store(image);
        try {
            return productRepository.save(new Product(
                category, name, imageUrl, artistName, ProductSource.ADMIN, null, adminId));
        } catch (RuntimeException e) {
            productImageStorage.delete(imageUrl); //db 저장 실패시 파일 정리
            throw e;
        }
    }

    // 관리자 상세 / 수정은 숨기지 않은 문구만 가능. 회원이 등록한 문구도 관리한다
    public Product getAdminProduct(Integer productId) {
        return productRepository.findById(productId)
            .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없어요."));
    }

    // 관리자 상품 수정. image가 없으면 기존 사진 유지
    @Transactional
    public Product updateAdminProduct(Integer productId, String name, String artistName,
                                      ProductCategory category, MultipartFile image) {

        Product product = getAdminProduct(productId);

        if (productRepository.existsByNameAndArtistNameAndSourceNotAndIdNotAndStatus(
            name, artistName, ProductSource.USER, productId, ProductStatus.ACTIVE)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "같은 상품명과 작가명의 상품이 이미 있어요.");
        }

        product.updateInfo(category, name, artistName);

        if (image != null && !image.isEmpty()) {
            String oldImageUrl = product.getImageUrl();
            String newImageUrl = productImageStorage.store(image);
            product.changeImage(newImageUrl);
            cleanUpImages(oldImageUrl, newImageUrl);
        }
        return product;   // 변경 감지로 커밋 시 UPDATE
    }

    // 관리자 상품 삭제 (숨김 처리)
    @Transactional
    public void hideAdminProduct(Integer productId) {
        getAdminProduct(productId).hide();
    }

    // 커밋되면 옛 사진을, 롤백되면 새 사진을 삭제 처리
    private void cleanUpImages(String oldImageUrl, String newImageUrl) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    deleteIfUploaded(oldImageUrl);
                } else {
                    productImageStorage.delete(newImageUrl);
                }
            }
        });
    }

    // 서비스 사용자가 올린 이미지 파일만 삭제
    private void deleteIfUploaded(String imageUrl) {
        if (imageUrl != null && imageUrl.startsWith("/uploads/products/")) {
            productImageStorage.delete(imageUrl);
        }
    }


}
