package com.zyntro.api.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record ProductComparisonDto(
        List<ComparedProductDto> products,
        List<ComparisonSpecGroupDto> specGroups,
        boolean categoryMismatchWarning,
        List<String> droppedSlugs,
        Map<String, String> resolvedRedirects
) {

    public record ComparedProductDto(
            String id,
            String slug,
            String name,
            String brandName,
            String categoryName,
            String categorySlug,
            String specTemplateId,
            String modelNumber,
            String primaryImageUrl,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            BigDecimal compareAtPrice,
            Integer discountPercent,
            boolean inStock,
            BigDecimal averageRating,
            int reviewCount,
            String warrantySummary,
            Map<String, List<String>> variantOptionsSummary
    ) {
    }

    public record ComparisonSpecGroupDto(
            String groupLabel,
            List<ComparisonSpecRowDto> rows
    ) {
    }

    public record ComparisonSpecRowDto(
            String key,
            String label,
            String unit,
            String dataType,
            boolean hasDifference,
            List<ComparisonSpecValueDto> values
    ) {
    }

    public record ComparisonSpecValueDto(
            String display,
            Object raw,
            boolean missing
    ) {
    }
}
