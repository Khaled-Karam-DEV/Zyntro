package com.zyntro.api.search.dto;

public record FacetOptionDto(
        String value,
        String label,
        long count,
        boolean selected,
        Integer level
) {
}
