package com.zyntro.api.storefront.dto;

import com.zyntro.api.storefront.domain.FlashDeal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public record AdminFlashDealDto(
        UUID id,
        String categorySlug,
        String titleEn,
        String titleAr,
        String brand,
        String specSummary,
        String iconKey,
        BigDecimal originalPrice,
        BigDecimal dealPrice,
        BigDecimal monthlyInstallment,
        int discountPercent,
        BigDecimal rating,
        Instant startsAt,
        Instant endsAt,
        int sortOrder,
        boolean active
) {
    public static AdminFlashDealDto from(FlashDeal d) {
        int discountPct = 0;
        if (d.getOriginalPrice() != null
                && d.getDealPrice() != null
                && d.getOriginalPrice().compareTo(BigDecimal.ZERO) > 0
                && d.getOriginalPrice().compareTo(d.getDealPrice()) > 0) {
            discountPct = d.getOriginalPrice()
                    .subtract(d.getDealPrice())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(d.getOriginalPrice(), 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        return new AdminFlashDealDto(
                d.getId(),
                d.getCategorySlug(),
                d.getTitleEn(),
                d.getTitleAr(),
                d.getBrand(),
                d.getSpecSummary(),
                d.getIconKey(),
                d.getOriginalPrice(),
                d.getDealPrice(),
                d.getMonthlyInstallment(),
                discountPct,
                d.getRating(),
                d.getStartsAt(),
                d.getEndsAt(),
                d.getSortOrder(),
                d.isActive()
        );
    }
}
