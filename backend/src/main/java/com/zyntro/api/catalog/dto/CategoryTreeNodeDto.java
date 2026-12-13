package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.CategoryDocument;

import java.util.List;

public record CategoryTreeNodeDto(
        String id,
        String slug,
        String name,
        String description,
        String iconKey,
        String imageUrl,
        int level,
        String specTemplateId,
        long productCount,
        int sortOrder,
        List<CategoryTreeNodeDto> children
) {
    public static CategoryTreeNodeDto from(CategoryDocument doc, boolean arabic, List<CategoryTreeNodeDto> children) {
        return new CategoryTreeNodeDto(
                doc.getId(),
                doc.getSlug(),
                arabic ? doc.getNameAr() : doc.getNameEn(),
                arabic ? doc.getDescriptionAr() : doc.getDescriptionEn(),
                doc.getIconKey(),
                doc.getImageUrl(),
                doc.getLevel(),
                doc.getSpecTemplateId(),
                doc.getProductCount(),
                doc.getSortOrder(),
                children
        );
    }
}
