package com.moadakku.product.service;

import com.moadakku.color.entity.Color;
import com.moadakku.color.repository.ColorRepository;
import com.moadakku.product.dto.ProductColorTagDto;
import com.moadakku.product.dto.ProductColorTagRequest;
import com.moadakku.product.dto.ProductThemeTagDto;
import com.moadakku.product.entity.Product;
import com.moadakku.product.entity.ProductColor;
import com.moadakku.product.entity.ProductTheme;
import com.moadakku.product.enums.ProductColorType;
import com.moadakku.product.enums.ProductStatus;
import com.moadakku.product.repository.ProductColorRepository;
import com.moadakku.product.repository.ProductRepository;
import com.moadakku.product.repository.ProductThemeRepository;
import com.moadakku.theme.entity.Theme;
import com.moadakku.theme.repository.ThemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductTagService {

    private final ProductRepository productRepository;
    private final ProductColorRepository productColorRepository;
    private final ProductThemeRepository productThemeRepository;
    private final ColorRepository colorRepository;
    private final ThemeRepository themeRepository;

    public List<ProductColorTagDto> getColorTags(Integer productId) {
        findActiveProduct(productId);
        return productColorRepository.findColorTags(productId);
    }

    public List<ProductThemeTagDto> getThemeTags(Integer productId) {
        findActiveProduct(productId);
        return productThemeRepository.findThemeTags(productId);
    }

    // 검수 화면 선택지
    public List<Color> getColorOptions() {
        return colorRepository.findAllByOrderByIdAsc();
    }

    public List<Theme> getThemeOptions() {
        return themeRepository.findAllByOrderByIdAsc();
    }

    // 요청 목록으로 전체 교체. 그대로 둔 태그만 기존 isAi를 유지하고, 바꾸거나 추가한 태그는 직접 입력(false)
    @Transactional
    public void replaceTags(Integer productId, List<ProductColorTagRequest> colors, List<Integer> themeIds) {
        // 문구 행을 잠근다. 저장이 동시에 두 번 들어오면 둘 다 지우고 둘 다 넣어서 UNIQUE 위반(500)이 났다
        productRepository.findByIdForUpdate(productId)
            .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "문구를 찾을 수 없어요."));
        validateColors(colors);
        validateThemes(themeIds);

        // 지우기 전에 기존 값을 기억해 둔다 (출처 유지 판단용)
        Map<Integer, ProductColor> oldColors = productColorRepository.findAllByProductId(productId).stream()
            .collect(Collectors.toMap(ProductColor::getColorId, pc -> pc));
        Map<Integer, Boolean> oldThemes = productThemeRepository.findAllByProductId(productId).stream()
            .collect(Collectors.toMap(ProductTheme::getThemeId, ProductTheme::isAi));

        productColorRepository.deleteAllByProductIdInBulk(productId);
        productThemeRepository.deleteAllByProductIdInBulk(productId);

        productColorRepository.saveAll(colors.stream()
            .map(c -> new ProductColor(productId, c.colorId(), c.colorType(), c.colorRatio(),
                keepsAi(oldColors.get(c.colorId()), c)))
            .toList());
        productThemeRepository.saveAll(themeIds.stream()
            .map(themeId -> new ProductTheme(productId, themeId, oldThemes.getOrDefault(themeId, false)))
            .toList());
    }

    // 색상/구분/비율이 모두 그대로인 AI 태그만 그대로 남긴다
    private boolean keepsAi(ProductColor old, ProductColorTagRequest request) {
        return old != null && old.isAi()
            && old.getProductColorType() == request.colorType()
            && old.getColorRatio().compareTo(request.colorRatio()) == 0;
    }

    // 작품 사진 검수(PostImageTagService)도 같은 기준으로 검사한다
    public void validateColors(List<ProductColorTagRequest> colors) {
        Set<Integer> ids = colors.stream().map(ProductColorTagRequest::colorId).collect(Collectors.toSet());
        if (ids.size() != colors.size()) {
            throw badRequest("같은 색상을 두 번 고를 수 없어요.");
        }
        long mainCount = colors.stream().filter(c -> c.colorType() == ProductColorType.MAIN).count();
        if (!colors.isEmpty() && mainCount != 1) {
            throw badRequest("대표색은 1개만 고를 수 있어요.");
        }
        if (colorRepository.findAllById(ids).size() != ids.size()) {
            throw badRequest("목록에 없는 색상이 있어요.");
        }

        BigDecimal total = colors.stream().map(ProductColorTagRequest::colorRatio)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (total.compareTo(BigDecimal.ONE) > 0) {
            throw badRequest("색상 비율의 합계는 100%를 넘을 수 없어요.");
        }
    }

    public void validateThemes(List<Integer> themeIds) {
        Set<Integer> ids = new HashSet<>(themeIds);
        if (ids.size() != themeIds.size()) {
            throw badRequest("같은 테마를 두 번 고를 수 없어요.");
        }
        if (themeIds.size() > 3) {
            throw badRequest("테마는 3개까지 고를 수 있어요.");
        }
        if (themeRepository.findAllById(ids).size() != ids.size()) {
            throw badRequest("목록에 없는 테마가 있어요.");
        }
    }

    private Product findActiveProduct(Integer productId) {
        return productRepository.findById(productId)
            .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "문구를 찾을 수 없어요."));
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
