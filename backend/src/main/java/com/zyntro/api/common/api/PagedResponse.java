package com.zyntro.api.common.api;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

public record PagedResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious
) {
    public static <E, T> PagedResponse<T> from(Page<E> pageData, Function<E, T> mapper) {
        List<T> mapped = pageData.getContent().stream().map(mapper).toList();
        return new PagedResponse<>(
                mapped,
                pageData.getNumber(),
                pageData.getSize(),
                pageData.getTotalElements(),
                pageData.getTotalPages(),
                pageData.hasNext(),
                pageData.hasPrevious()
        );
    }
}
