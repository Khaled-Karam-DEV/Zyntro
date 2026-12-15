package com.zyntro.api.product.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductMediaRequest(
        @NotBlank(message = "Media object key is required.")
        @Size(max = 260, message = "Media object key must not exceed 260 characters.")
        String objectKey,

        @Size(max = 200, message = "English alt text must not exceed 200 characters.")
        String altEn,

        @Size(max = 200, message = "Arabic alt text must not exceed 200 characters.")
        String altAr,

        @Min(value = 0, message = "Sort order cannot be negative.")
        int sortOrder,

        boolean primary
) {
}
