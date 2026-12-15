package com.zyntro.api.product.dto;

import com.zyntro.api.product.domain.WarrantyType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductWarrantyRequest(
        @NotNull(message = "Warranty duration in months is required.")
        @Min(value = 1, message = "Warranty duration must be at least 1 month.")
        @Max(value = 120, message = "Warranty duration must not exceed 120 months.")
        Integer durationMonths,

        @NotNull(message = "Warranty type is required.")
        WarrantyType type,

        @NotBlank(message = "English warranty provider is required.")
        @Size(max = 120, message = "English warranty provider must not exceed 120 characters.")
        String providerEn,

        @NotBlank(message = "Arabic warranty provider is required.")
        @Size(max = 120, message = "Arabic warranty provider must not exceed 120 characters.")
        String providerAr,

        @Size(max = 500, message = "English warranty notes must not exceed 500 characters.")
        String notesEn,

        @Size(max = 500, message = "Arabic warranty notes must not exceed 500 characters.")
        String notesAr
) {
}
