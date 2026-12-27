package com.moadakku.product.service;

import com.moadakku.color.repository.ColorRepository;
import com.moadakku.product.dto.ProductRequestDto;
import com.moadakku.product.dto.UserProductResponseDto;
import com.moadakku.product.entity.Product;
import com.moadakku.product.entity.ProductColor;
import com.moadakku.product.entity.ProductTheme;
import com.moadakku.product.entity.UserProduct;
import com.moadakku.product.enums.ProductColorType;
import com.moadakku.product.enums.ProductSource;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.repository.ProductColorRepository;
import com.moadakku.product.repository.ProductRepository;
import com.moadakku.product.repository.ProductThemeRepository;
import com.moadakku.product.repository.UserProductRepository;
import com.moadakku.tag.dto.TagResponseDto;
import com.moadakku.tag.enums.TagType;
import com.moadakku.theme.repository.ThemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 내 문구함에 담기, 상태 변경, 문구 직접 등록
@Service
@RequiredArgsConstructor
@Transactional
public class UserProductService {

    private final ProductRepository productRepository;
    private final UserProductRepository userProductRepository;
    private final ProductColorRepository productColorRepository;
    private final ProductThemeRepository productThemeRepository;
    private final ColorRepository colorRepository;
    private final ThemeRepository themeRepository;
    private final ProductImageStorage productImageStorage;

    // 검색한 문구를 내 문구함에 담기
    public UserProductResponseDto addUserProduct(Integer userId, Integer productId, UserProductStatus status) {
        validateStatus(status);
        productRepository.findById(productId)
            .filter(Product::isSearchable)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "문구를 찾을 수 없습니다."));

        // 문구함에서 삭제해도 행은 남아 있으므로, 다시 담으면 그 행을 되살린다
        UserProduct userProduct = userProductRepository.findByUserIdAndProductId(userId, productId)
            .orElseGet(() -> new UserProduct(userId, productId));
        if (userProduct.getId() != null && userProduct.getStatus() != UserProductStatus.DELETED) {
            throw alreadyAdded();
        }
        userProduct.changeStatus(status);

        try {
            return UserProductResponseDto.from(userProductRepository.saveAndFlush(userProduct));
        } catch (DataIntegrityViolationException exception) {
            // 버튼을 빠르게 두 번 누르면 확인 직후 다른 요청이 먼저 저장할 수 있다
            throw alreadyAdded();
        }
    }

    // 내 문구함에 있는 문구의 상태 변경. DELETED로 바꾸면 문구함에서 사라진다
    public UserProductResponseDto changeStatus(Integer userId, Integer userProductId, UserProductStatus status) {
        // 다른 회원의 문구는 찾지 못하게 회원 ID까지 함께 확인한다
        UserProduct userProduct = userProductRepository.findByIdAndUserId(userProductId, userId)
            .filter(found -> found.getStatus() != UserProductStatus.DELETED)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "내 문구함에 없는 문구입니다."));

        userProduct.changeStatus(status);
        return UserProductResponseDto.from(userProduct);
    }

    // 서비스에 없는 문구를 직접 등록하고 내 문구함에 담기. 하나라도 실패하면 모두 저장되지 않는다
    // analyzedTags는 AI가 추천한 태그다. AI 자동 태깅을 하지 않았으면 비어 있다
    public void createProduct(Integer userId, ProductRequestDto request, List<TagResponseDto> analyzedTags) {
        validateStatus(request.getStatus());
        List<Integer> colorIds = request.getColorIds().stream().distinct().toList();
        if (colorRepository.findAllById(colorIds).size() != colorIds.size()
                || !themeRepository.existsById(request.getThemeId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "목록에 없는 색상이나 테마입니다.");
        }

        String imageUrl = productImageStorage.store(request.getImage());
        deleteImageOnRollback(imageUrl);

        Product product = productRepository.save(new Product(
            request.getCategory(), request.getName(), imageUrl, request.getArtistName(),
            ProductSource.USER, null, userId));
        productColorRepository.saveAll(toProductColors(product.getId(), colorIds, analyzedTags));
        boolean aiTheme = analyzedTags.stream()
            .anyMatch(tag -> tag.type() == TagType.THEME && tag.id().equals(request.getThemeId()));
        productThemeRepository.save(new ProductTheme(product.getId(), request.getThemeId(), aiTheme));

        UserProduct userProduct = new UserProduct(userId, product.getId());
        userProduct.changeStatus(request.getStatus());
        userProductRepository.save(userProduct);
    }

    // 처음 고른 색상이 대표 색상이다. AI가 추천한 색상은 사진에서 계산한 비율을 그대로 쓴다
    // 직접 고른 색상은 남은 비율을 똑같이 나누고, 나누어떨어지지 않은 나머지는 그중 첫 번째 색상에 더한다
    private List<ProductColor> toProductColors(Integer productId, List<Integer> colorIds,
                                               List<TagResponseDto> analyzedTags) {
        Map<Integer, BigDecimal> ratios = new HashMap<>();
        analyzedTags.stream()
            .filter(tag -> tag.type() == TagType.COLOR && colorIds.contains((Integer) tag.id()))
            .forEach(tag -> ratios.put((Integer) tag.id(), tag.colorRatio()));

        List<Integer> directColorIds = colorIds.stream().filter(colorId -> !ratios.containsKey(colorId)).toList();
        Set<Integer> aiColorIds = Set.copyOf(ratios.keySet());
        if (!directColorIds.isEmpty()) {
            BigDecimal rest = BigDecimal.ONE
                .subtract(ratios.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).max(BigDecimal.ZERO);
            BigDecimal count = BigDecimal.valueOf(directColorIds.size());
            BigDecimal ratio = rest.divide(count, 3, RoundingMode.DOWN);
            directColorIds.forEach(colorId -> ratios.put(colorId, ratio));
            ratios.merge(directColorIds.getFirst(), rest.subtract(ratio.multiply(count)), BigDecimal::add);
        }

        return colorIds.stream().map(colorId -> new ProductColor(productId, colorId,
            colorId.equals(colorIds.getFirst()) ? ProductColorType.MAIN : ProductColorType.SUB,
            ratios.get(colorId), aiColorIds.contains(colorId))).toList();
    }

    // 파일은 DB처럼 되돌아가지 않으므로, 저장에 실패하면 올린 사진을 지운다
    private void deleteImageOnRollback(String imageUrl) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    productImageStorage.delete(imageUrl);
                }
            }
        });
    }

    // 새로 담는 문구를 처음부터 삭제 상태로 만들 수는 없다
    private void validateStatus(UserProductStatus status) {
        if (status == UserProductStatus.DELETED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "고를 수 없는 문구 상태입니다.");
        }
    }

    private ResponseStatusException alreadyAdded() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "이미 문구함에 있는 상품입니다.");
    }
}
