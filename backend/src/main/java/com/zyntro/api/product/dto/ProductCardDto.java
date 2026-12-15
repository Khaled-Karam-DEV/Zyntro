package com.zyntro.api.product.dto;

import java.math.BigDecimal;

public record ProductCardDto(
        String id,
        String slug,
        String name,
        String shortDescription,
        String modelNumber,
        String brandName,
        String brandSlug,
        String categoryName,
        String categorySlug,
        String primaryImageUrl,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal compareAtPrice,
        Integer discountPercent,
        boolean inStock,
        boolean hasVariants,
        boolean hasWarranty,
        boolean featured,
        BigDecimal averageRating,
        int reviewCount
) {
}
