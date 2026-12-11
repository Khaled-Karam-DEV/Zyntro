package com.zyntro.api.storefront.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record HeroBannerRequest(
        @NotBlank @Size(max = 200) String titleEn,
        @NotBlank @Size(max = 200) String titleAr,
        @NotBlank @Size(max = 500) String subtitleEn,
        @NotBlank @Size(max = 500) String subtitleAr,
        @NotBlank @Size(max = 500) String imageUrl,
        @NotBlank @Size(max = 80) String ctaLabelEn,
        @NotBlank @Size(max = 80) String ctaLabelAr,
        @NotBlank @Size(max = 255) String ctaLink,
        Instant startsAt,
        Instant endsAt,
        int sortOrder,
        boolean defaultBanner,
        boolean active
) {
}
