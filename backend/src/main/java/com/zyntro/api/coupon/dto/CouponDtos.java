package com.zyntro.api.coupon.dto;

import com.zyntro.api.coupon.domain.Coupon;
import com.zyntro.api.coupon.domain.DiscountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class CouponDtos {

    private CouponDtos() {
    }

    public record CouponRequest(
            @NotBlank @Size(min = 3, max = 50) String code,
            @NotBlank @Size(max = 255) String descriptionEn,
            @NotBlank @Size(max = 255) String descriptionAr,
            @NotNull DiscountType discountType,
            @NotNull @DecimalMin("0.01") BigDecimal discountValue,
            @DecimalMin("0.00") BigDecimal minOrderSubtotal,
            @DecimalMin("0.01") BigDecimal maxDiscountAmount,
            @Size(max = 120) String categorySlug,
            @Size(max = 120) String brandSlug,
            Instant startsAt,
            Instant expiresAt,
            @Min(1) Integer usageLimit,
            @Min(1) Integer perUserLimit,
            boolean active,
            Long version
    ) {
        public CouponRequest(
                String code,
                String descriptionEn,
                String descriptionAr,
                DiscountType discountType,
                BigDecimal discountValue,
                BigDecimal minOrderSubtotal,
                BigDecimal maxDiscountAmount,
                String categorySlug,
                String brandSlug,
                Instant startsAt,
                Instant expiresAt,
                Integer usageLimit,
                Integer perUserLimit,
                boolean active
        ) {
            this(
                    code, descriptionEn, descriptionAr, discountType, discountValue,
                    minOrderSubtotal, maxDiscountAmount, categorySlug, brandSlug,
                    startsAt, expiresAt, usageLimit, perUserLimit, active, null
            );
        }
    }

    public record CouponActiveRequest(@NotNull Boolean active) {
    }

    public record AdminCouponDto(
            UUID id,
            String code,
            String descriptionEn,
            String descriptionAr,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minOrderSubtotal,
            BigDecimal maxDiscountAmount,
            String categorySlug,
            String brandSlug,
            Instant startsAt,
            Instant expiresAt,
            Integer usageLimit,
            int perUserLimit,
            int usedCount,
            boolean active,
            long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static AdminCouponDto from(Coupon c) {
            return new AdminCouponDto(
                    c.getId(),
                    c.getCode(),
                    c.getDescriptionEn(),
                    c.getDescriptionAr(),
                    c.getDiscountType(),
                    c.getDiscountValue(),
                    c.getMinOrderSubtotal(),
                    c.getMaxDiscountAmount(),
                    c.getCategorySlug(),
                    c.getBrandSlug(),
                    c.getStartsAt(),
                    c.getExpiresAt(),
                    c.getUsageLimit(),
                    c.getPerUserLimit(),
                    c.getUsedCount(),
                    c.isActive(),
                    c.getVersion(),
                    c.getCreatedAt(),
                    c.getUpdatedAt()
            );
        }
    }

    public record CouponItemInput(
            String categorySlug,
            SetSlugAncestors categoryAncestors,
            String brandSlug,
            BigDecimal lineTotal
    ) {
    }

    public record SetSlugAncestors(java.util.Set<String> slugs) {
        public boolean contains(String slug) {
            return slugs != null && slugs.contains(slug);
        }
    }

    public record CouponEvaluation(
            boolean valid,
            UUID couponId,
            String code,
            String description,
            BigDecimal discountAmount,
            String errorCode,
            String message
    ) {
        public static CouponEvaluation invalid(String code, String errorCode, String message) {
            return new CouponEvaluation(false, null, code, null, BigDecimal.ZERO.setScale(2), errorCode, message);
        }
    }
}
