package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.BrandDocument;

import java.time.Instant;
import java.util.List;

public record AdminBrandDto(
        String id,
        String slug,
        String nameEn,
        String nameAr,
        String logoUrl,
        String countryOfOrigin,
        String officialWarrantyEn,
        String officialWarrantyAr,
        List<String> categorySlugs,
        long productCount,
        boolean featured,
        int sortOrder,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static AdminBrandDto from(BrandDocument doc) {
        return new AdminBrandDto(
                doc.getId(),
                doc.getSlug(),
                doc.getNameEn(),
                doc.getNameAr(),
                doc.getLogoUrl(),
                doc.getCountryOfOrigin(),
                doc.getOfficialWarrantyEn(),
                doc.getOfficialWarrantyAr(),
                doc.getCategorySlugs() == null ? List.of() : List.copyOf(doc.getCategorySlugs()),
                doc.getProductCount(),
                doc.isFeatured(),
                doc.getSortOrder(),
                doc.isActive(),
                doc.getCreatedAt(),
                doc.getUpdatedAt(),
                doc.getVersion()
        );
    }
}
