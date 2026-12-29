package com.moadakku.admin.dto;

import com.moadakku.product.entity.Product;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.ProductSource;

import java.util.List;

public record AdminProductResponse(
    Integer productId,
    String name,
    String artistName,
    ProductCategory category,
    String imageUrl,
    ProductSource source,   // 출처. USER면 회원이 등록한 문구
    List<String> colors,
    List<String> themes
) {

    public static AdminProductResponse from(Product product, List<String> colors, List<String> themes) {
        return new AdminProductResponse(
            product.getId(), product.getName(), product.getArtistName(),
            product.getCategory(), product.getImageUrl(), product.getSource(), colors, themes);
    }

}
