package com.zyntro.api.search.dto;

import java.util.List;

public record SearchFacetsDto(
        List<FacetOptionDto> categories,
        List<FacetOptionDto> brands,
        PriceRangeFacetDto priceRange,
        long inStockCount,
        long discountedCount,
        List<SpecFacetDto> specs
) {
    public static SearchFacetsDto empty(PriceRangeFacetDto priceRange) {
        return new SearchFacetsDto(List.of(), List.of(), priceRange, 0L, 0L, List.of());
    }
}
