package com.zyntro.api.catalog.dto;

import java.util.List;
import java.util.Map;

public record SpecValidationResultDto(
        boolean valid,
        String categorySlug,
        String specTemplateSlug,
        int schemaVersion,
        String inheritedFromCategorySlug,
        Map<String, String> fieldErrors,
        List<String> warnings
) {
}
