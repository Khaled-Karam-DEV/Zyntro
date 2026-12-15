package com.zyntro.api.product.dto;

import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public record ProductRequest(
        @NotBlank(message = "Product slug is required.")
        @Size(max = 140, message = "Slug must not exceed 140 characters.")
        String slug,

        @NotBlank(message = "Category ID is required.")
        @Size(max = 64, message = "Category ID must not exceed 64 characters.")
        String categoryId,

        @NotBlank(message = "Brand ID is required.")
        @Size(max = 64, message = "Brand ID must not exceed 64 characters.")
        String brandId,

        @Size(max = 80, message = "Model number must not exceed 80 characters.")
        String modelNumber,

        @NotBlank(message = "English product name is required.")
        @Size(max = 180, message = "English name must not exceed 180 characters.")
        String nameEn,

        @NotBlank(message = "Arabic product name is required.")
        @Size(max = 180, message = "Arabic name must not exceed 180 characters.")
        String nameAr,

        @Size(max = 320, message = "English short description must not exceed 320 characters.")
        String shortDescriptionEn,

        @Size(max = 320, message = "Arabic short description must not exceed 320 characters.")
        String shortDescriptionAr,

        @Size(max = 8000, message = "English description must not exceed 8000 characters.")
        String descriptionEn,

        @Size(max = 8000, message = "Arabic description must not exceed 8000 characters.")
        String descriptionAr,

        ProductStatus status,
        boolean featured,

        @Size(max = 12, message = "Product gallery supports at most 12 images.")
        List<@NotNull(message = "Gallery entry cannot be null.") @Valid ProductMediaRequest> gallery,

        @NotEmpty(message = "At least one product variant/SKU is required.")
        @Size(max = 50, message = "A product supports at most 50 variants.")
        List<@NotNull(message = "Variant entry cannot be null.") @Valid ProductVariantRequest> variants,

        @Size(max = 60, message = "Specifications map must not exceed 60 entries.")
        Map<String, Object> specs,

        @Size(max = 20, message = "Key features support at most 20 groups.")
        List<@NotNull(message = "Key feature group cannot be null.") @Valid ProductKeyFeatureGroup> keyFeatures,

        @Valid
        ProductWarrantyRequest warranty,

        Long version
) {
}
