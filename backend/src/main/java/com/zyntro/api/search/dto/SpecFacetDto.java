package com.zyntro.api.search.dto;

import com.zyntro.api.catalog.domain.SpecFieldType;

import java.math.BigDecimal;
import java.util.List;

public record SpecFacetDto(
        String key,
        String label,
        String group,
        SpecFieldType dataType,
        String unit,
        List<FacetOptionDto> options,
        BigDecimal minValue,
        BigDecimal maxValue,
        List<String> selectedValues,
        BigDecimal selectedMin,
        BigDecimal selectedMax
) {
}
