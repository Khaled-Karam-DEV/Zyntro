package com.zyntro.api.catalog.dto;

import java.util.List;

public record CategoryDetailDto(
        String id,
        String slug,
        String canonicalSlug,
        String parentId,
        int level,
        String name,
        String description,
        String iconKey,
        String imageUrl,
        long productCount,
        SpecTemplateDto resolvedSpecTemplate,
        String inheritedFromCategorySlug,
        List<BrandDto> brands,
        List<CategoryTreeNodeDto> children
) {
}
