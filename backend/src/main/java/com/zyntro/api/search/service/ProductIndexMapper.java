package com.zyntro.api.search.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.domain.VariantOption;
import com.zyntro.api.product.dto.ProductCardDto;
import com.zyntro.api.search.dto.ProductSuggestDto;
import com.zyntro.api.search.typesense.TypesenseProductSchema;
import com.zyntro.api.search.util.SearchTextNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Converts MongoDB catalog entities into Typesense documents and maps search hits back to storefront DTOs. */
@Component
@RequiredArgsConstructor
public class ProductIndexMapper {

    private final MediaStorageService mediaStorageService;

    public boolean isCategoryHierarchyActive(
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

    public boolean isProductVisible(
            ProductDocument product,
            Map<String, CategoryDocument> allCategoriesById,
            Map<String, BrandDocument> activeBrandsById
    ) {
        if (product == null || product.getStatus() != ProductStatus.PUBLISHED) {
            return false;
        }
        if (product.getBrandId() == null || !activeBrandsById.containsKey(product.getBrandId())) {
            return false;
        }
        CategoryDocument leafCategory = allCategoriesById.get(product.getCategoryId());
        return isCategoryHierarchyActive(leafCategory, allCategoriesById);
    }

    public Optional<ResolvedTemplateContext> resolveEffectiveTemplate(
            CategoryDocument category,
            Map<String, CategoryDocument> allCategoriesById,
            Map<String, SpecTemplateDocument> activeTemplatesById
    ) {
        if (category == null) {
            return Optional.empty();
        }
        if (category.getSpecTemplateId() != null && !category.getSpecTemplateId().isBlank()) {
            SpecTemplateDocument own = activeTemplatesById.get(category.getSpecTemplateId());
            if (own != null && own.isActive()) {
                return Optional.of(new ResolvedTemplateContext(own, null));
            }
        }
        List<String> ancestors = category.getAncestors();
        if (ancestors != null) {
            for (int i = ancestors.size() - 1; i >= 0; i--) {
                CategoryDocument anc = allCategoriesById.get(ancestors.get(i));
                if (anc != null && anc.isActive()
                        && anc.getSpecTemplateId() != null && !anc.getSpecTemplateId().isBlank()) {
                    SpecTemplateDocument ancTemplate = activeTemplatesById.get(anc.getSpecTemplateId());
                    if (ancTemplate != null && ancTemplate.isActive()) {
                        return Optional.of(new ResolvedTemplateContext(ancTemplate, anc.getSlug()));
                    }
                }
            }
        }
        return Optional.empty();
    }

    public Map<String, Object> toTypesenseDocument(
            ProductDocument doc,
            BrandDocument brand,
            CategoryDocument leafCategory,
            Map<String, CategoryDocument> allCategoriesById,
            SpecTemplateDocument effectiveTemplate
    ) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", doc.getId());
        out.put("slug", doc.getSlug());

        String nameEn = safeString(doc.getNameEn());
        String nameAr = fallbackText(doc.getNameAr(), nameEn);
        out.put("nameEn", nameEn);
        out.put("nameAr", nameAr);
        out.put("nameSearch", SearchTextNormalizer.normalizeDocumentText(nameEn + " " + nameAr));

        if (doc.getShortDescriptionEn() != null && !doc.getShortDescriptionEn().isBlank()) {
            out.put("shortDescriptionEn", doc.getShortDescriptionEn());
        }
        if (doc.getShortDescriptionAr() != null && !doc.getShortDescriptionAr().isBlank()) {
            out.put("shortDescriptionAr", doc.getShortDescriptionAr());
        }

        if (doc.getModelNumber() != null && !doc.getModelNumber().isBlank()) {
            out.put("modelNumber", doc.getModelNumber());
        }

        List<ProductVariant> activeVariants = activeVariantsOf(doc);
        List<String> skus = collectSkus(doc, activeVariants);
        if (!skus.isEmpty()) {
            out.put("skus", skus);
        }

        out.put("brandId", brand.getId());
        out.put("brandSlug", brand.getSlug());
        out.put("brandNameEn", safeString(brand.getNameEn()));
        out.put("brandNameAr", fallbackText(brand.getNameAr(), brand.getNameEn()));
        out.put("brandSearch", SearchTextNormalizer.normalizeDocumentText(
                safeString(brand.getNameEn()) + " " + safeString(brand.getNameAr())
        ));

        out.put("categoryId", leafCategory.getId());
        out.put("categorySlug", leafCategory.getSlug());
        out.put("categoryNameEn", safeString(leafCategory.getNameEn()));
        out.put("categoryNameAr", fallbackText(leafCategory.getNameAr(), leafCategory.getNameEn()));

        List<String> pathIds = new ArrayList<>();
        List<String> pathSlugs = new ArrayList<>();
        StringBuilder catSearchBuilder = new StringBuilder();
        if (leafCategory.getAncestors() != null) {
            for (String ancId : leafCategory.getAncestors()) {
                CategoryDocument anc = allCategoriesById.get(ancId);
                if (anc != null) {
                    pathIds.add(anc.getId());
                    pathSlugs.add(anc.getSlug());
                    catSearchBuilder.append(safeString(anc.getNameEn())).append(' ')
                            .append(safeString(anc.getNameAr())).append(' ');
                }
            }
        }
        pathIds.add(leafCategory.getId());
        pathSlugs.add(leafCategory.getSlug());
        catSearchBuilder.append(safeString(leafCategory.getNameEn())).append(' ')
                .append(safeString(leafCategory.getNameAr()));

        out.put("categoryPathIds", pathIds);
        out.put("categoryPathSlugs", pathSlugs);
        out.put("categorySearch", SearchTextNormalizer.normalizeDocumentText(catSearchBuilder.toString()));

        String descSearch = buildDescriptionSearchText(doc, activeVariants);
        if (!descSearch.isEmpty()) {
            out.put("descriptionSearch", descSearch);
        }

        String primaryImageKey = resolvePrimaryImageObjectKey(doc);
        String primaryImageUrl = resolvePrimaryImageUrl(doc);
        if (primaryImageKey != null && !primaryImageKey.isBlank()) {
            out.put("primaryImageKey", primaryImageKey);
        }
        if (primaryImageUrl != null && !primaryImageUrl.isBlank()) {
            out.put("primaryImageUrl", primaryImageUrl);
        }

        PricingMeta pricing = computePricingMeta(doc, activeVariants);
        out.put("minPrice", pricing.minPrice().doubleValue());
        out.put("maxPrice", pricing.maxPrice().doubleValue());
        out.put("minPriceExact", pricing.minPrice().toPlainString());
        out.put("maxPriceExact", pricing.maxPrice().toPlainString());
        if (pricing.compareAtPrice() != null) {
            out.put("compareAtPriceExact", pricing.compareAtPrice().toPlainString());
        }
        if (pricing.discountPercent() != null) {
            out.put("discountPercent", pricing.discountPercent());
        }

        out.put("hasDiscount", doc.isHasDiscount());
        out.put("inStock", doc.isInStock());
        out.put("hasVariants", activeVariants.size() > 1);
        out.put("hasWarranty", doc.getWarranty() != null);
        out.put("featured", doc.isFeatured());

        RatingSummary rating = doc.getRatingSummary() == null ? RatingSummary.empty() : doc.getRatingSummary();
        BigDecimal avgRating = rating.getAverageRating() == null ? BigDecimal.ZERO : rating.getAverageRating();
        out.put("averageRating", avgRating.doubleValue());
        out.put("reviewCount", rating.getReviewCount());

        Instant createdAt = doc.getCreatedAt() != null ? doc.getCreatedAt() : Instant.now();
        out.put(TypesenseProductSchema.DEFAULT_SORTING_FIELD, createdAt.toEpochMilli());

        StringBuilder specSearchBuilder = new StringBuilder();
        populateSpecFields(doc.getSpecs(), effectiveTemplate, out, specSearchBuilder);
        String specSearch = SearchTextNormalizer.normalizeDocumentText(specSearchBuilder.toString());
        if (!specSearch.isEmpty()) {
            out.put("specSearch", specSearch);
        }

        return out;
    }

    public ProductCardDto toCardDto(Map<String, Object> doc, boolean arabic) {
        String name = arabic
                ? fallbackText(asString(doc.get("nameAr")), asString(doc.get("nameEn")))
                : asString(doc.get("nameEn"));
        String shortDesc = arabic
                ? fallbackText(asString(doc.get("shortDescriptionAr")), asString(doc.get("shortDescriptionEn")))
                : fallbackText(asString(doc.get("shortDescriptionEn")), asString(doc.get("shortDescriptionAr")));
        String brandName = arabic
                ? fallbackText(asString(doc.get("brandNameAr")), asString(doc.get("brandNameEn")))
                : asString(doc.get("brandNameEn"));
        String categoryName = arabic
                ? fallbackText(asString(doc.get("categoryNameAr")), asString(doc.get("categoryNameEn")))
                : asString(doc.get("categoryNameEn"));

        String primaryImageKey = asString(doc.get("primaryImageKey"));
        String primaryImageUrl = (primaryImageKey != null && !primaryImageKey.isBlank())
                ? mediaStorageService.buildPublicUrl(primaryImageKey)
                : asString(doc.get("primaryImageUrl"));

        BigDecimal minPrice = parseExactDecimal(doc.get("minPriceExact"), doc.get("minPrice"));
        BigDecimal maxPrice = parseExactDecimal(doc.get("maxPriceExact"), doc.get("maxPrice"));
        BigDecimal compareAtPrice = parseExactDecimal(doc.get("compareAtPriceExact"), null);
        Integer discountPercent = asInteger(doc.get("discountPercent"));
        BigDecimal avgRating = parseExactDecimal(null, doc.get("averageRating"));
        if (avgRating != null) {
            avgRating = avgRating.setScale(2, RoundingMode.HALF_UP);
        } else {
            avgRating = new BigDecimal("0.00");
        }

        return new ProductCardDto(
                asString(doc.get("id")),
                asString(doc.get("slug")),
                safeString(name),
                shortDesc,
                asString(doc.get("modelNumber")),
                safeString(brandName),
                safeString(asString(doc.get("brandSlug"))),
                safeString(categoryName),
                safeString(asString(doc.get("categorySlug"))),
                primaryImageUrl,
                minPrice,
                maxPrice,
                compareAtPrice,
                discountPercent,
                asBoolean(doc.get("inStock")),
                asBoolean(doc.get("hasVariants")),
                asBoolean(doc.get("hasWarranty")),
                asBoolean(doc.get("featured")),
                avgRating,
                asInt(doc.get("reviewCount"))
        );
    }

    public ProductCardDto toCardDto(
            ProductDocument doc,
            boolean arabic,
            Map<String, CategoryDocument> categoryMap,
            Map<String, BrandDocument> brandMap
    ) {
        CategoryDocument cat = categoryMap.get(doc.getCategoryId());
        BrandDocument brand = brandMap.get(doc.getBrandId());
        List<ProductVariant> activeVariants = activeVariantsOf(doc);
        PricingMeta pricing = computePricingMeta(doc, activeVariants);
        RatingSummary summary = doc.getRatingSummary() == null ? RatingSummary.empty() : doc.getRatingSummary();

        return new ProductCardDto(
                doc.getId(),
                doc.getSlug(),
                arabic ? fallbackText(doc.getNameAr(), doc.getNameEn()) : doc.getNameEn(),
                arabic ? fallbackText(doc.getShortDescriptionAr(), doc.getShortDescriptionEn()) : doc.getShortDescriptionEn(),
                doc.getModelNumber(),
                brand == null ? "" : (arabic ? fallbackText(brand.getNameAr(), brand.getNameEn()) : brand.getNameEn()),
                brand == null ? "" : brand.getSlug(),
                cat == null ? "" : (arabic ? fallbackText(cat.getNameAr(), cat.getNameEn()) : cat.getNameEn()),
                cat == null ? "" : cat.getSlug(),
                resolvePrimaryImageUrl(doc),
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

    public ProductSuggestDto toSuggestDto(Map<String, Object> doc, boolean arabic) {
        String name = arabic
                ? fallbackText(asString(doc.get("nameAr")), asString(doc.get("nameEn")))
                : asString(doc.get("nameEn"));
        String brandName = arabic
                ? fallbackText(asString(doc.get("brandNameAr")), asString(doc.get("brandNameEn")))
                : asString(doc.get("brandNameEn"));
        String categoryName = arabic
                ? fallbackText(asString(doc.get("categoryNameAr")), asString(doc.get("categoryNameEn")))
                : asString(doc.get("categoryNameEn"));

        String primaryImageKey = asString(doc.get("primaryImageKey"));
        String primaryImageUrl = (primaryImageKey != null && !primaryImageKey.isBlank())
                ? mediaStorageService.buildPublicUrl(primaryImageKey)
                : asString(doc.get("primaryImageUrl"));

        return new ProductSuggestDto(
                asString(doc.get("id")),
                asString(doc.get("slug")),
                SearchTextNormalizer.toPlainText(name),
                SearchTextNormalizer.toPlainText(brandName),
                SearchTextNormalizer.toPlainText(categoryName),
                primaryImageUrl,
                parseExactDecimal(doc.get("minPriceExact"), doc.get("minPrice")),
                asInteger(doc.get("discountPercent")),
                asBoolean(doc.get("inStock"))
        );
    }

    public ProductSuggestDto toSuggestDto(
            ProductDocument doc,
            boolean arabic,
            Map<String, CategoryDocument> categoryMap,
            Map<String, BrandDocument> brandMap
    ) {
        CategoryDocument cat = categoryMap.get(doc.getCategoryId());
        BrandDocument brand = brandMap.get(doc.getBrandId());
        List<ProductVariant> activeVariants = activeVariantsOf(doc);
        PricingMeta pricing = computePricingMeta(doc, activeVariants);

        return new ProductSuggestDto(
                doc.getId(),
                doc.getSlug(),
                SearchTextNormalizer.toPlainText(arabic ? fallbackText(doc.getNameAr(), doc.getNameEn()) : doc.getNameEn()),
                SearchTextNormalizer.toPlainText(brand == null ? "" : (arabic ? fallbackText(brand.getNameAr(), brand.getNameEn()) : brand.getNameEn())),
                SearchTextNormalizer.toPlainText(cat == null ? "" : (arabic ? fallbackText(cat.getNameAr(), cat.getNameEn()) : cat.getNameEn())),
                resolvePrimaryImageUrl(doc),
                pricing.minPrice(),
                pricing.discountPercent(),
                doc.isInStock()
        );
    }

    private void populateSpecFields(
            Map<String, Object> specs,
            SpecTemplateDocument template,
            Map<String, Object> out,
            StringBuilder specSearchBuilder
    ) {
        if (specs == null || specs.isEmpty()) {
            return;
        }
        if (template == null || template.getFields() == null) {
            for (Object val : specs.values()) {
                if (val instanceof String s && !s.isBlank()) {
                    specSearchBuilder.append(s).append(' ');
                }
            }
            return;
        }

        for (SpecFieldDefinition field : template.getFields()) {
            Object raw = specs.get(field.getKey());
            if (raw == null) {
                continue;
            }
            SpecFieldType type = field.getDataType();
            String fieldName = TypesenseProductSchema.specFieldName(field);
            if (type == SpecFieldType.NUMBER) {
                Double numeric = toFiniteDouble(raw);
                if (numeric != null) {
                    if (fieldName != null) {
                        out.put(fieldName, numeric);
                    }
                    specSearchBuilder.append(formatNumberToken(numeric)).append(' ');
                    if (field.getUnitEn() != null && !field.getUnitEn().isBlank()) {
                        specSearchBuilder.append(field.getUnitEn()).append(' ');
                    }
                }
            } else if (type == SpecFieldType.BOOLEAN) {
                Boolean boolVal = toBoolean(raw);
                if (boolVal != null) {
                    if (fieldName != null) {
                        out.put(fieldName, boolVal);
                    }
                    if (Boolean.TRUE.equals(boolVal)) {
                        specSearchBuilder.append(safeString(field.getLabelEn())).append(' ')
                                .append(safeString(field.getLabelAr())).append(' ');
                    }
                }
            } else if (type == SpecFieldType.ENUM) {
                String str = String.valueOf(raw).trim();
                if (!str.isEmpty()) {
                    if (fieldName != null) {
                        out.put(fieldName, str);
                    }
                    appendOptionLabels(field, str, specSearchBuilder);
                }
            } else if (type == SpecFieldType.MULTI_ENUM && raw instanceof Collection<?> coll) {
                List<String> values = new ArrayList<>();
                for (Object item : coll) {
                    if (item != null) {
                        String s = String.valueOf(item).trim();
                        if (!s.isEmpty()) {
                            values.add(s);
                            appendOptionLabels(field, s, specSearchBuilder);
                        }
                    }
                }
                if (!values.isEmpty() && fieldName != null) {
                    out.put(fieldName, values);
                }
            } else if (type == SpecFieldType.TEXT) {
                String text = String.valueOf(raw).trim();
                if (!text.isEmpty()) {
                    specSearchBuilder.append(text).append(' ');
                }
            }
        }
    }

    private void appendOptionLabels(SpecFieldDefinition field, String rawVal, StringBuilder sb) {
        sb.append(rawVal).append(' ');
        if (field.getAllowedValues() != null) {
            for (SpecOption opt : field.getAllowedValues()) {
                if (Objects.equals(opt.getValue(), rawVal)) {
                    sb.append(safeString(opt.getLabelEn())).append(' ')
                            .append(safeString(opt.getLabelAr())).append(' ');
                    break;
                }
            }
        }
    }

    private String buildDescriptionSearchText(ProductDocument doc, List<ProductVariant> activeVariants) {
        StringBuilder sb = new StringBuilder();
        appendIfNotBlank(sb, doc.getShortDescriptionEn());
        appendIfNotBlank(sb, doc.getShortDescriptionAr());
        appendIfNotBlank(sb, doc.getDescriptionEn());
        appendIfNotBlank(sb, doc.getDescriptionAr());

        if (doc.getKeyFeatures() != null) {
            for (ProductKeyFeatureGroup group : doc.getKeyFeatures()) {
                if (group == null) {
                    continue;
                }
                appendIfNotBlank(sb, group.getTitleEn());
                appendIfNotBlank(sb, group.getTitleAr());
                if (group.getBulletsEn() != null) {
                    group.getBulletsEn().forEach(b -> appendIfNotBlank(sb, b));
                }
                if (group.getBulletsAr() != null) {
                    group.getBulletsAr().forEach(b -> appendIfNotBlank(sb, b));
                }
            }
        }
        for (ProductVariant variant : activeVariants) {
            appendIfNotBlank(sb, variant.getLabelEn());
            appendIfNotBlank(sb, variant.getLabelAr());
            if (variant.getOptions() != null) {
                for (VariantOption opt : variant.getOptions()) {
                    if (opt != null) {
                        appendIfNotBlank(sb, opt.getValueEn());
                        appendIfNotBlank(sb, opt.getValueAr());
                    }
                }
            }
        }
        return SearchTextNormalizer.normalizeDocumentText(sb.toString());
    }

    private List<ProductVariant> activeVariantsOf(ProductDocument doc) {
        if (doc.getVariants() == null) {
            return List.of();
        }
        return doc.getVariants().stream().filter(ProductVariant::isActive).toList();
    }

    private List<String> collectSkus(ProductDocument doc, List<ProductVariant> activeVariants) {
        Set<String> skus = new LinkedHashSet<>();
        List<ProductVariant> source = activeVariants.isEmpty()
                ? (doc.getVariants() == null ? List.of() : doc.getVariants())
                : activeVariants;
        for (ProductVariant v : source) {
            if (v.getSku() != null && !v.getSku().isBlank()) {
                skus.add(v.getSku());
            }
        }
        return List.copyOf(skus);
    }

    private PricingMeta computePricingMeta(ProductDocument doc, List<ProductVariant> activeVariants) {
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

    private Integer computeDiscountPercent(BigDecimal price, BigDecimal compareAtPrice) {
        if (price == null || compareAtPrice == null || compareAtPrice.compareTo(price) <= 0) {
            return null;
        }
        BigDecimal savings = compareAtPrice.subtract(price);
        return savings.multiply(BigDecimal.valueOf(100))
                .divide(compareAtPrice, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    private String resolvePrimaryImageObjectKey(ProductDocument doc) {
        if (doc.getGallery() == null || doc.getGallery().isEmpty()) {
            return null;
        }
        ProductMediaItem item = doc.getGallery().stream()
                .filter(ProductMediaItem::isPrimary)
                .findFirst()
                .orElse(doc.getGallery().get(0));
        return item.getObjectKey();
    }

    private String resolvePrimaryImageUrl(ProductDocument doc) {
        if (doc.getGallery() == null || doc.getGallery().isEmpty()) {
            return null;
        }
        ProductMediaItem item = doc.getGallery().stream()
                .filter(ProductMediaItem::isPrimary)
                .findFirst()
                .orElse(doc.getGallery().get(0));
        if (item.getObjectKey() != null && !item.getObjectKey().isBlank()) {
            return mediaStorageService.buildPublicUrl(item.getObjectKey());
        }
        return item.getUrl();
    }

    private static void appendIfNotBlank(StringBuilder sb, String text) {
        if (text != null && !text.isBlank()) {
            sb.append(text).append(' ');
        }
    }

    private static Double toFiniteDouble(Object raw) {
        if (raw instanceof Number n) {
            double d = n.doubleValue();
            return Double.isFinite(d) ? d : null;
        }
        if (raw instanceof String s && !s.isBlank()) {
            try {
                double d = Double.parseDouble(s.trim());
                return Double.isFinite(d) ? d : null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Boolean toBoolean(Object raw) {
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw instanceof String s) {
            if ("true".equalsIgnoreCase(s.trim())) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(s.trim())) {
                return Boolean.FALSE;
            }
        }
        return null;
    }

    private static String formatNumberToken(double d) {
        if (d == Math.rint(d)) {
            return String.valueOf((long) d);
        }
        return BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
    }

    private static String asString(Object val) {
        return val == null ? null : String.valueOf(val);
    }

    private static BigDecimal parseExactDecimal(Object exactStr, Object fallbackNum) {
        if (exactStr instanceof String s && !s.isBlank()) {
            try {
                return new BigDecimal(s.trim());
            } catch (NumberFormatException ignored) {
                // fallback below
            }
        }
        if (fallbackNum instanceof Number n) {
            double d = n.doubleValue();
            if (Double.isFinite(d)) {
                return BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP);
            }
        }
        return null;
    }

    private static Integer asInteger(Object val) {
        if (val instanceof Number n) {
            return n.intValue();
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static int asInt(Object val) {
        Integer i = asInteger(val);
        return i == null ? 0 : i;
    }

    private static boolean asBoolean(Object val) {
        if (val instanceof Boolean b) {
            return b;
        }
        return val != null && Boolean.parseBoolean(String.valueOf(val));
    }

    private static String safeString(String val) {
        return val == null ? "" : val;
    }

    private static String fallbackText(String primary, String secondary) {
        return (primary != null && !primary.isBlank()) ? primary : safeString(secondary);
    }

    public record ResolvedTemplateContext(SpecTemplateDocument template, String inheritedFromCategorySlug) {
    }

    private record PricingMeta(
            BigDecimal minPrice,
            BigDecimal maxPrice,
            BigDecimal compareAtPrice,
            Integer discountPercent
    ) {
    }
}
