package com.zyntro.api.search.dto;

import com.zyntro.api.product.dto.ProductCardDto;

import java.util.List;

public record SearchResponseDto(
        List<ProductCardDto> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious,
        String query,
        String sort,
        long searchTimeMs,
        boolean fallbackUsed,
        SearchCategoryContextDto resolvedCategory,
        SearchFacetsDto facets
) {
}
