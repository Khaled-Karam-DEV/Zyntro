package com.zyntro.api.search.dto;

import java.math.BigDecimal;

public record ProductSuggestDto(
        String id,
        String slug,
        String name,
        String brandName,
        String categoryName,
        String primaryImageUrl,
        BigDecimal minPrice,
        Integer discountPercent,
        boolean inStock
) {
}
