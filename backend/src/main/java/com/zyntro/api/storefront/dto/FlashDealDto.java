package com.zyntro.api.storefront.dto;

import com.zyntro.api.storefront.domain.FlashDeal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public record FlashDealDto(
        UUID id,
        String categorySlug,
        String title,
        String brand,
        String specSummary,
        String iconKey,
        BigDecimal originalPrice,
        BigDecimal dealPrice,
        BigDecimal monthlyInstallment,
        BigDecimal rating,
        int discountPercent,
        Instant endsAt,
        String productSlug,
        String primaryImageUrl
) {
    public FlashDealDto(
            UUID id,
            String categorySlug,
            String title,
            String brand,
            String specSummary,
            String iconKey,
            BigDecimal originalPrice,
            BigDecimal dealPrice,
            BigDecimal monthlyInstallment,
            BigDecimal rating,
            int discountPercent,
            Instant endsAt
    ) {
        this(
                id,
                categorySlug,
                title,
                brand,
                specSummary,
                iconKey,
                originalPrice,
                dealPrice,
                monthlyInstallment,
                rating,
                discountPercent,
                endsAt,
                null,
                null
        );
    }

    public static FlashDealDto from(FlashDeal deal, boolean arabic) {
        return from(deal, arabic, null, null);
    }

    public static FlashDealDto from(
            FlashDeal deal,
            boolean arabic,
            String productSlug,
            String primaryImageUrl
    ) {
        int discountPercent = 0;
        if (deal.getOriginalPrice() != null
                && deal.getDealPrice() != null
                && deal.getOriginalPrice().compareTo(BigDecimal.ZERO) > 0
                && deal.getDealPrice().compareTo(deal.getOriginalPrice()) < 0) {
            discountPercent = deal.getOriginalPrice()
                    .subtract(deal.getDealPrice())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(deal.getOriginalPrice(), 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        return new FlashDealDto(
                deal.getId(),
                deal.getCategorySlug(),
                arabic ? deal.getTitleAr() : deal.getTitleEn(),
                deal.getBrand(),
                deal.getSpecSummary(),
                deal.getIconKey(),
                deal.getOriginalPrice(),
                deal.getDealPrice(),
                deal.getMonthlyInstallment(),
                deal.getRating(),
                discountPercent,
                deal.getEndsAt(),
                productSlug,
                primaryImageUrl
        );
    }
}
