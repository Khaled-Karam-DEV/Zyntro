package com.zyntro.api.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SpecTemplateRequest(
        @NotBlank @Size(max = 120) String slug,
        @NotBlank @Size(max = 120) String nameEn,
        @NotBlank @Size(max = 120) String nameAr,
        @Size(max = 500) String descriptionEn,
        @Size(max = 500) String descriptionAr,
        boolean active,
        @NotEmpty @Size(max = 100) List<@Valid SpecFieldRequest> fields,
        Long version
) {
    @AssertTrue(message = "slug must contain lowercase letters, numbers, and hyphens only")
    public boolean isSlugValid() {
        return CatalogValidationSupport.isValidKebabSlug(slug);
    }
}
