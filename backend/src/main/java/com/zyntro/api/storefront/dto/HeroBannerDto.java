package com.zyntro.api.storefront.dto;

import com.zyntro.api.storefront.domain.HeroBanner;

import java.time.Instant;
import java.util.UUID;

public record HeroBannerDto(
        UUID id,
        String title,
        String subtitle,
        String imageUrl,
        String ctaLabel,
        String ctaLink,
        Instant endsAt,
        boolean isDefault
) {
    public static HeroBannerDto from(HeroBanner banner, boolean arabic) {
        return new HeroBannerDto(
                banner.getId(),
                arabic ? banner.getTitleAr() : banner.getTitleEn(),
                arabic ? banner.getSubtitleAr() : banner.getSubtitleEn(),
                banner.getImageUrl(),
                arabic ? banner.getCtaLabelAr() : banner.getCtaLabelEn(),
                banner.getCtaLink(),
                banner.getEndsAt(),
                banner.isDefaultBanner()
        );
    }
}
