package com.zyntro.api.storefront.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Locale;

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
    @AssertTrue(message = "imageUrl must be a relative path starting with '/' or an https:// URL")
    public boolean isImageUrlSafe() {
        if (imageUrl == null) {
            return false;
        }
        String trimmed = imageUrl.trim();
        return isSafeRelativePath(trimmed) || trimmed.toLowerCase(Locale.ROOT).startsWith("https://");
    }

    @AssertTrue(message = "ctaLink must be a relative path starting with '/', '#', or an https:// URL")
    public boolean isCtaLinkSafe() {
        if (ctaLink == null) {
            return false;
        }
        String trimmed = ctaLink.trim();
        return isSafeRelativePath(trimmed)
                || trimmed.startsWith("#")
                || trimmed.toLowerCase(Locale.ROOT).startsWith("https://");
    }

    private static boolean isSafeRelativePath(String value) {
        return value.startsWith("/") && !value.startsWith("//") && !value.startsWith("/\\");
    }

    @AssertTrue(message = "endsAt must be after startsAt")
    public boolean isScheduleValid() {
        return startsAt == null || endsAt == null || endsAt.isAfter(startsAt);
    }
}
