package com.zyntro.api.storefront.dto;

import com.zyntro.api.storefront.domain.HeroBanner;

import java.time.Instant;
import java.util.UUID;

public record AdminHeroBannerDto(
        UUID id,
        String titleEn,
        String titleAr,
        String subtitleEn,
        String subtitleAr,
        String imageUrl,
        String ctaLabelEn,
        String ctaLabelAr,
        String ctaLink,
        Instant startsAt,
        Instant endsAt,
        int sortOrder,
        boolean defaultBanner,
        boolean active
) {
    public static AdminHeroBannerDto from(HeroBanner b) {
        return new AdminHeroBannerDto(
                b.getId(),
                b.getTitleEn(),
                b.getTitleAr(),
                b.getSubtitleEn(),
                b.getSubtitleAr(),
                b.getImageUrl(),
                b.getCtaLabelEn(),
                b.getCtaLabelAr(),
                b.getCtaLink(),
                b.getStartsAt(),
                b.getEndsAt(),
                b.getSortOrder(),
                b.isDefaultBanner(),
                b.isActive()
        );
    }
}
