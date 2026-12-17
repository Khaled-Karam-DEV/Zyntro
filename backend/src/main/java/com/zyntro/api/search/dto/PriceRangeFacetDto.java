package com.zyntro.api.search.dto;

import java.math.BigDecimal;

public record PriceRangeFacetDto(
        BigDecimal min,
        BigDecimal max,
        BigDecimal selectedMin,
        BigDecimal selectedMax
) {
}
