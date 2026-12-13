package com.zyntro.api.catalog.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank @Size(max = 120) String slug,
        @Size(max = 64) String parentId,
        @NotBlank @Size(max = 120) String nameEn,
        @NotBlank @Size(max = 120) String nameAr,
        @Size(max = 500) String descriptionEn,
        @Size(max = 500) String descriptionAr,
        @NotBlank @Size(max = 64) String iconKey,
        @Size(max = 500) String imageUrl,
        @Size(max = 64) String specTemplateId,
        int sortOrder,
        boolean active,
        Long version
) {
    @AssertTrue(message = "slug must contain lowercase letters, numbers, and hyphens only")
    public boolean isSlugValid() {
        return CatalogValidationSupport.isValidKebabSlug(slug);
    }

    @AssertTrue(message = "imageUrl must be blank, start with '/', or use https://")
    public boolean isImageUrlSafe() {
        return CatalogValidationSupport.isSafeOptionalUrl(imageUrl);
    }
}
