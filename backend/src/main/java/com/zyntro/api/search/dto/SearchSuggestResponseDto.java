package com.zyntro.api.search.dto;

import java.util.List;

public record SearchSuggestResponseDto(
        String query,
        List<ProductSuggestDto> products,
        List<SimpleSuggestRefDto> categories,
        List<SimpleSuggestRefDto> brands,
        boolean fallbackUsed
) {
}
