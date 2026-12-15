package com.zyntro.api.product.dto;

import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.ProductWarranty;
import com.zyntro.api.product.domain.RatingSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record AdminProductDto(
        String id,
        String slug,
        List<String> previousSlugs,
        String categoryId,
        List<String> categoryPathIds,
        String brandId,
        String modelNumber,
        String nameEn,
        String nameAr,
        String shortDescriptionEn,
        String shortDescriptionAr,
        String descriptionEn,
        String descriptionAr,
        ProductStatus status,
        boolean featured,
        List<ProductMediaItem> gallery,
        List<ProductVariant> variants,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        boolean hasDiscount,
        boolean inStock,
        String specTemplateId,
        Integer specTemplateVersion,
        Map<String, Object> specs,
        List<ProductKeyFeatureGroup> keyFeatures,
        ProductWarranty warranty,
        RatingSummary ratingSummary,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static AdminProductDto from(ProductDocument doc) {
        return new AdminProductDto(
                doc.getId(),
                doc.getSlug(),
                doc.getPreviousSlugs(),
                doc.getCategoryId(),
                doc.getCategoryPathIds(),
                doc.getBrandId(),
                doc.getModelNumber(),
                doc.getNameEn(),
                doc.getNameAr(),
                doc.getShortDescriptionEn(),
                doc.getShortDescriptionAr(),
                doc.getDescriptionEn(),
                doc.getDescriptionAr(),
                doc.getStatus(),
                doc.isFeatured(),
                doc.getGallery(),
                doc.getVariants(),
                doc.getMinPrice(),
                doc.getMaxPrice(),
                doc.isHasDiscount(),
                doc.isInStock(),
                doc.getSpecTemplateId(),
                doc.getSpecTemplateVersion(),
                doc.getSpecs(),
                doc.getKeyFeatures() == null ? List.of() : doc.getKeyFeatures(),
                doc.getWarranty(),
                doc.getRatingSummary(),
                doc.getCreatedAt(),
                doc.getUpdatedAt(),
                doc.getVersion()
        );
    }
}
