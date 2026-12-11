package com.zyntro.api.storefront.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record MegaMenuNodeRequest(
        UUID parentId,
        @NotBlank @Size(max = 120) String slug,
        @NotBlank @Size(max = 120) String nameEn,
        @NotBlank @Size(max = 120) String nameAr,
        @NotBlank @Size(max = 64) String iconKey,
        @Min(0) int itemCount,
        int sortOrder,
        boolean active
) {
}
