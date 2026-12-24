package com.moadakku.product.dto;

import com.moadakku.product.entity.Product;
import com.moadakku.product.entity.UserProduct;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;

import java.time.LocalDate;
import java.util.List;

// 문구 상세 화면에 보여줄 값
public record ProductDetailResponseDto(
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    List<ProductColorResponseDto> colors,
    String themeName,
    Integer userProductId,               // 내 문구함에 없으면 null
    UserProductStatus userProductStatus, // 내 문구함에 없으면 null
    int usageCount,
    LocalDate lastUsedDate,              // 아직 안 썼으면 null
    List<UsageHistoryResponseDto> usages // 최근 사용 이력
) {

    // userProduct는 내 문구함에 없으면 null로 넘긴다
    public static ProductDetailResponseDto of(Product product, UserProduct userProduct,
                                              List<ProductColorResponseDto> colors, String themeName,
                                              List<UsageHistoryResponseDto> usages) {
        boolean registered = userProduct != null;

        return new ProductDetailResponseDto(
            product.getId(),
            product.getName(),
            product.getArtistName(),
            product.getCategory(),
            product.getImageUrl(),
            colors,
            themeName,
            registered ? userProduct.getId() : null,
            registered ? userProduct.getStatus() : null,
            registered ? userProduct.getUsageCount() : 0,
            registered ? userProduct.getLastUsedDate() : null,
            usages
        );
    }
}
