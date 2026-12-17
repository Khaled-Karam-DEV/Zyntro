package com.zyntro.api.search.dto;

public record SimpleSuggestRefDto(
        String slug,
        String name,
        long productCount
) {
}
