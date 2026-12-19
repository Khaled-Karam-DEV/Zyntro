package com.zyntro.api.product.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.dto.ProductCardDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Shared pure projection helpers for product visibility, pricing metadata, media URLs,
 * and ProductCardDto mapping used identically across ProductService, ProductIndexMapper,
 * and storefront deal enrichment.
 */
public final class ProductProjectionSupport {

    private ProductProjectionSupport() {
    }

    public record PricingMeta(
            BigDecimal minPrice,
            BigDecimal maxPrice,
            BigDecimal compareAtPrice,
            Integer discountPercent
    ) {
    }

    public static Map<String, CategoryDocument> loadCategoryMapWithAncestors(
            CategoryRepository categoryRepository,
            Collection<String> seedCategoryIds
    ) {
        Map<String, CategoryDocument> categoryMap = new HashMap<>();
        if (seedCategoryIds == null || seedCategoryIds.isEmpty()) {
            return categoryMap;
        }
        Set<String> allIds = new HashSet<>(seedCategoryIds);
        categoryRepository.findAllById(allIds).forEach(c -> {
            categoryMap.put(c.getId(), c);
            if (c.getAncestors() != null) {
                allIds.addAll(c.getAncestors());
            }
        });
        Set<String> missingAncestors = new HashSet<>(allIds);
        missingAncestors.removeAll(categoryMap.keySet());
        if (!missingAncestors.isEmpty()) {
            categoryRepository.findAllById(missingAncestors).forEach(c -> categoryMap.put(c.getId(), c));
        }
        return categoryMap;
    }

    public static boolean isCategoryHierarchyActive(
            CategoryDocument category,
            Map<String, CategoryDocument> allCategoriesById
    ) {
        if (category == null || !category.isActive()) {
            return false;
        }
        if (category.getAncestors() != null) {
            for (String ancId : category.getAncestors()) {
                CategoryDocument anc = allCategoriesById.get(ancId);
                if (anc == null || !anc.isActive()) {
                    return false;
                }
            }
        }
        return true;
    }

    public static List<ProductVariant> activeVariantsOf(ProductDocument doc) {
        if (doc == null || doc.getVariants() == null) {
            return List.of();
        }
        return doc.getVariants().stream()
                .filter(ProductVariant::isActive)
                .toList();
    }

    public static PricingMeta computePricingMeta(ProductDocument doc, List<ProductVariant> activeVariants) {
        ProductVariant headlineVariant = activeVariants.stream()
                .filter(v -> v.isDefaultVariant() && v.getStockQuantity() > 0)
                .findFirst()
                .or(() -> activeVariants.stream().filter(v -> v.getStockQuantity() > 0).findFirst())
                .or(() -> activeVariants.stream().filter(ProductVariant::isDefaultVariant).findFirst())
                .or(() -> activeVariants.isEmpty() ? Optional.empty() : Optional.of(activeVariants.get(0)))
                .orElse(null);

        BigDecimal compareAt = headlineVariant != null ? headlineVariant.getCompareAtPrice() : null;
        Integer discountPct = computeDiscountPercent(
                headlineVariant != null ? headlineVariant.getPrice() : doc.getMinPrice(),
                compareAt
        );
        if (discountPct == null) {
            for (ProductVariant variant : activeVariants) {
                Integer candidatePct = computeDiscountPercent(variant.getPrice(), variant.getCompareAtPrice());
                if (candidatePct != null && (discountPct == null || candidatePct > discountPct)) {
                    discountPct = candidatePct;
                    compareAt = variant.getCompareAtPrice();
                }
            }
        }

        BigDecimal minPrice = doc.getMinPrice() != null ? doc.getMinPrice() : BigDecimal.ZERO;
        BigDecimal maxPrice = doc.getMaxPrice() != null ? doc.getMaxPrice() : minPrice;
        return new PricingMeta(minPrice, maxPrice, compareAt, discountPct);
    }

    public static Integer computeDiscountPercent(BigDecimal price, BigDecimal compareAtPrice) {
        if (price == null || compareAtPrice == null || compareAtPrice.compareTo(price) <= 0) {
            return null;
        }
        BigDecimal savings = compareAtPrice.subtract(price);
        return savings.multiply(BigDecimal.valueOf(100))
                .divide(compareAtPrice, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    public static ProductMediaItem resolvePrimaryMediaItem(ProductDocument doc) {
        if (doc == null || doc.getGallery() == null || doc.getGallery().isEmpty()) {
            return null;
        }
        return doc.getGallery().stream()
                .filter(ProductMediaItem::isPrimary)
                .findFirst()
                .orElse(doc.getGallery().get(0));
    }

    public static String resolvePrimaryImageObjectKey(ProductDocument doc) {
        ProductMediaItem item = resolvePrimaryMediaItem(doc);
        return item == null ? null : item.getObjectKey();
    }

    public static String resolvePrimaryImageUrl(ProductDocument doc, MediaStorageService mediaStorageService) {
        ProductMediaItem item = resolvePrimaryMediaItem(doc);
        if (item == null) {
            return null;
        }
        if (item.getObjectKey() != null && !item.getObjectKey().isBlank() && mediaStorageService != null) {
            return mediaStorageService.buildPublicUrl(item.getObjectKey());
        }
        return item.getUrl();
    }

    public static ProductCardDto toCardDto(
            ProductDocument doc,
            boolean arabic,
            Map<String, CategoryDocument> categoryMap,
            Map<String, BrandDocument> brandMap,
            MediaStorageService mediaStorageService
    ) {
        CategoryDocument cat = categoryMap.get(doc.getCategoryId());
        BrandDocument brand = brandMap.get(doc.getBrandId());
        List<ProductVariant> activeVariants = activeVariantsOf(doc);
        PricingMeta pricing = computePricingMeta(doc, activeVariants);
        RatingSummary summary = doc.getRatingSummary() == null ? RatingSummary.empty() : doc.getRatingSummary();

        return new ProductCardDto(
                doc.getId(),
                doc.getSlug(),
                arabic ? CatalogValidationSupport.fallbackText(doc.getNameAr(), doc.getNameEn()) : doc.getNameEn(),
                arabic
                        ? CatalogValidationSupport.fallbackText(doc.getShortDescriptionAr(), doc.getShortDescriptionEn())
                        : doc.getShortDescriptionEn(),
                doc.getModelNumber(),
                brand == null
                        ? ""
                        : (arabic ? CatalogValidationSupport.fallbackText(brand.getNameAr(), brand.getNameEn()) : brand.getNameEn()),
                brand == null ? "" : brand.getSlug(),
                cat == null
                        ? ""
                        : (arabic ? CatalogValidationSupport.fallbackText(cat.getNameAr(), cat.getNameEn()) : cat.getNameEn()),
                cat == null ? "" : cat.getSlug(),
                resolvePrimaryImageUrl(doc, mediaStorageService),
                pricing.minPrice(),
                pricing.maxPrice(),
                pricing.compareAtPrice(),
                pricing.discountPercent(),
                doc.isInStock(),
                activeVariants.size() > 1,
                doc.getWarranty() != null,
                doc.isFeatured(),
                summary.getAverageRating(),
                summary.getReviewCount()
        );
    }
}
