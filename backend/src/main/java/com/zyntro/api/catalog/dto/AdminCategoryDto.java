package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.CategoryDocument;

import java.time.Instant;
import java.util.List;

public record AdminCategoryDto(
        String id,
        String slug,
        List<String> previousSlugs,
        String parentId,
        List<String> ancestors,
        int level,
        String nameEn,
        String nameAr,
        String descriptionEn,
        String descriptionAr,
        String iconKey,
        String imageUrl,
        String specTemplateId,
        long productCount,
        int sortOrder,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static AdminCategoryDto from(CategoryDocument doc) {
        return new AdminCategoryDto(
                doc.getId(),
                doc.getSlug(),
                doc.getPreviousSlugs() == null ? List.of() : List.copyOf(doc.getPreviousSlugs()),
                doc.getParentId(),
                doc.getAncestors() == null ? List.of() : List.copyOf(doc.getAncestors()),
                doc.getLevel(),
                doc.getNameEn(),
                doc.getNameAr(),
                doc.getDescriptionEn(),
                doc.getDescriptionAr(),
                doc.getIconKey(),
                doc.getImageUrl(),
                doc.getSpecTemplateId(),
                doc.getProductCount(),
                doc.getSortOrder(),
                doc.isActive(),
                doc.getCreatedAt(),
                doc.getUpdatedAt(),
                doc.getVersion()
        );
    }
}
