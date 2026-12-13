package com.zyntro.api.catalog.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BrandRequest(
        @NotBlank @Size(max = 120) String slug,
        @NotBlank @Size(max = 120) String nameEn,
        @NotBlank @Size(max = 120) String nameAr,
        @Size(max = 500) String logoUrl,
        @Size(max = 80) String countryOfOrigin,
        @Size(max = 240) String officialWarrantyEn,
        @Size(max = 240) String officialWarrantyAr,
        @Size(max = 100) List<@NotBlank @Size(max = 120) String> categorySlugs,
        boolean featured,
        int sortOrder,
        boolean active,
        Long version
) {
    @AssertTrue(message = "slug must contain lowercase letters, numbers, and hyphens only")
    public boolean isSlugValid() {
        return CatalogValidationSupport.isValidKebabSlug(slug);
    }

    @AssertTrue(message = "logoUrl must be blank, start with '/', or use https://")
    public boolean isLogoUrlSafe() {
        return CatalogValidationSupport.isSafeOptionalUrl(logoUrl);
    }
}
