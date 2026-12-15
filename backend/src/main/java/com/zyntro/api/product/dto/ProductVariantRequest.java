package com.zyntro.api.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record ProductVariantRequest(
        @Size(max = 64, message = "Variant ID must not exceed 64 characters.")
        String id,

        @NotBlank(message = "SKU is required.")
        @Size(max = 64, message = "SKU must not exceed 64 characters.")
        String sku,

        @Size(max = 120, message = "English variant label must not exceed 120 characters.")
        String labelEn,

        @Size(max = 120, message = "Arabic variant label must not exceed 120 characters.")
        String labelAr,

        @Size(max = 8, message = "A variant supports at most 8 options.")
        List<@NotNull(message = "Variant option cannot be null.") @Valid VariantOptionRequest> options,

        @NotNull(message = "Variant price is required.")
        @DecimalMin(value = "0.01", message = "Variant price must be greater than 0.")
        @Digits(integer = 10, fraction = 2, message = "Price must have at most 2 decimal places.")
        BigDecimal price,

        @DecimalMin(value = "0.01", message = "Compare-at price must be greater than 0.")
        @Digits(integer = 10, fraction = 2, message = "Compare-at price must have at most 2 decimal places.")
        BigDecimal compareAtPrice,

        @Min(value = 0, message = "Stock quantity cannot be negative.")
        @Max(value = 1_000_000, message = "Stock quantity must not exceed 1,000,000.")
        int stockQuantity,

        boolean active,
        boolean defaultVariant,

        @Size(max = 10, message = "Variant image list must not exceed 10 keys.")
        List<String> imageKeys
) {
}
