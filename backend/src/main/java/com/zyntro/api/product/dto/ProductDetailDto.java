package com.zyntro.api.product.dto;

import com.zyntro.api.product.domain.WarrantyType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ProductDetailDto(
        String id,
        String requestedSlug,
        String canonicalSlug,
        String name,
        String shortDescription,
        String description,
        String modelNumber,
        BrandSummaryDto brand,
        List<CategoryBreadcrumbDto> breadcrumbs,
        List<ProductMediaDto> gallery,
        List<ProductVariantDto> variants,
        String defaultSelectedVariantId,
        List<ProductSpecGroupDto> specGroups,
        List<KeyFeatureGroupDto> keyFeatures,
        ProductWarrantyDto warranty,
        RatingSummaryDto ratingSummary,
        Instant createdAt,
        Instant updatedAt
) {
    public record BrandSummaryDto(String id, String slug, String name, String logoUrl) {
    }

    public record CategoryBreadcrumbDto(String id, String slug, String name) {
    }

    public record ProductMediaDto(String objectKey, String url, String alt, int sortOrder, boolean primary) {
    }

    public record VariantOptionDto(String name, String value) {
    }

    public record ProductVariantDto(
            String id,
            String sku,
            String label,
            List<VariantOptionDto> options,
            BigDecimal price,
            BigDecimal compareAtPrice,
            Integer discountPercent,
            int stockQuantity,
            boolean inStock,
            boolean defaultVariant,
            List<String> imageKeys
    ) {
    }

    public record ProductSpecEntryDto(
            String key,
            String label,
            String displayValue,
            Object rawValue,
            String unit,
            boolean comparable
    ) {
    }

    public record ProductSpecGroupDto(String groupName, List<ProductSpecEntryDto> items) {
    }

    public record KeyFeatureGroupDto(String title, List<String> bullets) {
    }

    public record ProductWarrantyDto(
            int durationMonths,
            WarrantyType type,
            String provider,
            String notes
    ) {
    }

    public record RatingSummaryDto(
            BigDecimal averageRating,
            int reviewCount,
            int verifiedReviewCount,
            Map<Integer, Integer> distribution
    ) {
        public static RatingSummaryDto from(com.zyntro.api.product.domain.RatingSummary summary) {
            com.zyntro.api.product.domain.RatingSummary effective =
                    summary == null ? com.zyntro.api.product.domain.RatingSummary.empty() : summary;
            return new RatingSummaryDto(
                    effective.getAverageRating(),
                    effective.getReviewCount(),
                    effective.getVerifiedReviewCount(),
                    effective.toDistributionMap()
            );
        }
    }
}
