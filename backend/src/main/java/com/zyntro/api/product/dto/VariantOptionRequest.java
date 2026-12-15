package com.zyntro.api.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VariantOptionRequest(
        @NotBlank(message = "Option English name is required.")
        @Size(max = 60, message = "Option English name must not exceed 60 characters.")
        String nameEn,

        @NotBlank(message = "Option Arabic name is required.")
        @Size(max = 60, message = "Option Arabic name must not exceed 60 characters.")
        String nameAr,

        @NotBlank(message = "Option English value is required.")
        @Size(max = 80, message = "Option English value must not exceed 80 characters.")
        String valueEn,

        @NotBlank(message = "Option Arabic value is required.")
        @Size(max = 80, message = "Option Arabic value must not exceed 80 characters.")
        String valueAr
) {
}
