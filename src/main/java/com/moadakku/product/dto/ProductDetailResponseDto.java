package com.moadakku.product.dto;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.moadakku.product.entity.Product;
import com.moadakku.product.entity.UserProduct;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;

import java.time.LocalDate;
import java.util.List;

// 문구 상세 화면에 보여줄 값. 문구 상세 API의 응답으로도 쓰며, 응답에는 명세서에 있는 값만 넣는다
@JsonIncludeProperties({"productId", "name", "artistName", "category", "imageUrl", "color", "theme", "owned", "status"})
public record ProductDetailResponseDto(
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    List<ProductColorResponseDto> colors,
    List<String> themeNames,
    Integer userProductId,               // 내 문구함에 없으면 null
    UserProductStatus userProductStatus, // 내 문구함에 없으면 null
    int usageCount,
    LocalDate lastUsedDate,              // 아직 안 썼으면 null
    List<UsageHistoryResponseDto> usages, // 최근 사용 이력
    String registerNickname,             // 회원이 등록한 문구면 등록한 회원 닉네임, 아니면 null
    boolean reportable                   // 다른 회원이 등록한 문구라서 신고할 수 있는지
) {

    // userProduct는 내 문구함에 없으면 null로 넘긴다
    public static ProductDetailResponseDto of(Product product, UserProduct userProduct,
                                              List<ProductColorResponseDto> colors, List<String> themeNames,
                                              List<UsageHistoryResponseDto> usages, String registerNickname,
                                              boolean reportable) {
        boolean registered = userProduct != null;

        return new ProductDetailResponseDto(
            product.getId(),
            product.getName(),
            product.getArtistName(),
            product.getCategory(),
            product.getImageUrl(),
            colors,
            themeNames,
            registered ? userProduct.getId() : null,
            registered ? userProduct.getStatus() : null,
            registered ? userProduct.getUsageCount() : 0,
            registered ? userProduct.getLastUsedDate() : null,
            usages,
            registerNickname,
            reportable
        );
    }

    // 아래 네 값은 API 응답에만 쓴다. 색상은 대표 색상, 테마는 처음 고른 테마가 맨 앞에 온다
    @JsonProperty("color")
    public String color() {
        return colors.isEmpty() ? null : colors.getFirst().name();
    }

    @JsonProperty("theme")
    public String theme() {
        return themeNames.isEmpty() ? null : themeNames.getFirst();
    }

    @JsonProperty("owned")
    public boolean owned() {
        return userProductStatus == UserProductStatus.ACTIVE;
    }

    @JsonProperty("status")
    public UserProductStatus status() {
        return userProductStatus;
    }
}
