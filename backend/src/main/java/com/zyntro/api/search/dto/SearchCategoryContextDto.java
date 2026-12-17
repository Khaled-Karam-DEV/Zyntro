package com.zyntro.api.search.dto;

public record SearchCategoryContextDto(
        String slug,
        String name,
        String parentSlug,
        String specTemplateName,
        String inheritedFromCategorySlug,
        boolean hasMixedChildTemplates
) {
}
