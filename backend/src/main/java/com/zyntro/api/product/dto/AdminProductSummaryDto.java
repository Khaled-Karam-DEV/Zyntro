package com.zyntro.api.product.dto;

import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record AdminProductSummaryDto(
        String id,
        String slug,
        String nameEn,
        String nameAr,
        String modelNumber,
        String categoryId,
        String categoryNameEn,
        String brandId,
        String brandNameEn,
        ProductStatus status,
        boolean featured,
        String primaryImageUrl,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        int variantCount,
        int totalStock,
        boolean hasWarranty,
        BigDecimal averageRating,
        int reviewCount,
        Instant updatedAt,
        Long version
) {
    public static AdminProductSummaryDto from(
            ProductDocument doc,
            String categoryNameEn,
            String brandNameEn,
            String primaryImageUrl
    ) {
        int totalStock = doc.getVariants() == null ? 0 : doc.getVariants().stream()
                .mapToInt(v -> Math.max(0, v.getStockQuantity()))
                .sum();
        BigDecimal avgRating = doc.getRatingSummary() == null ? BigDecimal.ZERO : doc.getRatingSummary().getAverageRating();
        int revCount = doc.getRatingSummary() == null ? 0 : doc.getRatingSummary().getReviewCount();
        return new AdminProductSummaryDto(
                doc.getId(),
                doc.getSlug(),
                doc.getNameEn(),
                doc.getNameAr(),
                doc.getModelNumber(),
                doc.getCategoryId(),
                categoryNameEn,
                doc.getBrandId(),
                brandNameEn,
                doc.getStatus(),
                doc.isFeatured(),
                primaryImageUrl,
                doc.getMinPrice(),
                doc.getMaxPrice(),
                doc.getVariants() == null ? 0 : doc.getVariants().size(),
                totalStock,
                doc.getWarranty() != null,
                avgRating,
                revCount,
                doc.getUpdatedAt(),
                doc.getVersion()
        );
    }
}
