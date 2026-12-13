package com.zyntro.api.storefront.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record FlashDealRequest(
        @NotBlank @Size(max = 120) String categorySlug,
        @NotBlank @Size(max = 220) String titleEn,
        @NotBlank @Size(max = 220) String titleAr,
        @NotBlank @Size(max = 80) String brand,
        @NotBlank @Size(max = 200) String specSummary,
        @NotBlank @Size(max = 64) String iconKey,
        @NotNull @DecimalMin("0.01") BigDecimal originalPrice,
        @NotNull @DecimalMin("0.01") BigDecimal dealPrice,
        @NotNull @DecimalMin("0.01") BigDecimal monthlyInstallment,
        @NotNull @DecimalMin("0.0") BigDecimal rating,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        int sortOrder,
        boolean active
) {
    @AssertTrue(message = "endsAt must be after startsAt")
    public boolean isWindowValid() {
        return startsAt == null || endsAt == null || endsAt.isAfter(startsAt);
    }

    @AssertTrue(message = "dealPrice must not exceed originalPrice")
    public boolean isDealPriceValid() {
        return originalPrice == null || dealPrice == null || dealPrice.compareTo(originalPrice) <= 0;
    }
}
