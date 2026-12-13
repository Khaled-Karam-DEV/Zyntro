package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.BrandDocument;

import java.util.List;

public record BrandDto(
        String id,
        String slug,
        String name,
        String logoUrl,
        String countryOfOrigin,
        String officialWarranty,
        List<String> categorySlugs,
        boolean featured,
        int sortOrder
) {
    public static BrandDto from(BrandDocument doc, boolean arabic) {
        return new BrandDto(
                doc.getId(),
                doc.getSlug(),
                arabic ? doc.getNameAr() : doc.getNameEn(),
                doc.getLogoUrl(),
                doc.getCountryOfOrigin(),
                arabic ? doc.getOfficialWarrantyAr() : doc.getOfficialWarrantyEn(),
                doc.getCategorySlugs() == null ? List.of() : List.copyOf(doc.getCategorySlugs()),
                doc.isFeatured(),
                doc.getSortOrder()
        );
    }
}
