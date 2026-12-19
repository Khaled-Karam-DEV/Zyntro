package com.zyntro.api.product.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.ProductWarranty;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.domain.VariantOption;
import com.zyntro.api.product.domain.WarrantyType;
import com.zyntro.api.product.dto.ProductComparisonDto;
import com.zyntro.api.product.dto.ProductComparisonDto.ComparedProductDto;
import com.zyntro.api.product.dto.ProductComparisonDto.ComparisonSpecGroupDto;
import com.zyntro.api.product.dto.ProductComparisonDto.ComparisonSpecRowDto;
import com.zyntro.api.product.dto.ProductComparisonDto.ComparisonSpecValueDto;
import com.zyntro.api.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductComparisonService {

    static final int MAX_COMPARE_SLUGS = 4;
    static final int MAX_SLUG_LENGTH = 120;
    static final int MAX_RAW_SLUGS_LENGTH = 600;
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final String MISSING_DISPLAY = "—";
    private static final String MISSING_CANONICAL = "__MISSING__";

    private static final TypeReference<ProductComparisonDto> COMPARISON_TYPE = new TypeReference<>() {
    };

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final SpecTemplateRepository specTemplateRepository;
    private final MediaStorageService mediaStorageService;
    private final CatalogCacheService cacheService;

    public ProductComparisonDto compareProducts(String rawSlugs, String rawLocale) {
        List<String> requestedSlugs = parseAndValidateSlugs(rawSlugs);
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);

        List<String> sortedSlugs = new ArrayList<>(requestedSlugs);
        Collections.sort(sortedSlugs);
        String cacheKey = "compare:" + locale + ":" + String.join(",", sortedSlugs);

        AtomicReference<ProductComparisonDto> emptyUncached = new AtomicReference<>();
        ProductComparisonDto cached = cacheService.getOrLoad(
                cacheKey,
                COMPARISON_TYPE,
                () -> {
                    ProductComparisonDto built = buildComparison(sortedSlugs, arabic);
                    if (built.products().isEmpty()) {
                        emptyUncached.set(built);
                        return null;
                    }
                    return built;
                }
        );
        ProductComparisonDto resolved = cached != null ? cached : emptyUncached.get();
        if (resolved == null) {
            return new ProductComparisonDto(List.of(), List.of(), false, requestedSlugs, Map.of());
        }
        return reorderForCaller(resolved, requestedSlugs);
    }

    private List<String> parseAndValidateSlugs(String rawSlugs) {
        if (rawSlugs == null || rawSlugs.isBlank()) {
            throw new AppException(
                    "INVALID_COMPARE_SLUGS",
                    "At least 1 product slug is required for comparison.",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (rawSlugs.length() > MAX_RAW_SLUGS_LENGTH) {
            throw new AppException(
                    "INVALID_COMPARE_SLUGS",
                    "Compare query exceeds maximum allowed length.",
                    HttpStatus.BAD_REQUEST
            );
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String token : rawSlugs.split(",")) {
            String normalized = token.trim().toLowerCase(Locale.ROOT);
            if (normalized.isEmpty()) {
                continue;
            }
            if (normalized.length() > MAX_SLUG_LENGTH || !SLUG_PATTERN.matcher(normalized).matches()) {
                throw new AppException(
                        "INVALID_COMPARE_SLUGS",
                        "Invalid product slug '" + normalized + "'.",
                        HttpStatus.BAD_REQUEST
                );
            }
            unique.add(normalized);
            if (unique.size() > MAX_COMPARE_SLUGS) {
                throw new AppException(
                        "INVALID_COMPARE_SLUGS",
                        "You can compare at most " + MAX_COMPARE_SLUGS + " products at once.",
                        HttpStatus.BAD_REQUEST
                );
            }
        }
        if (unique.isEmpty()) {
            throw new AppException(
                    "INVALID_COMPARE_SLUGS",
                    "At least 1 valid product slug is required for comparison.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return new ArrayList<>(unique);
    }

    private ProductComparisonDto buildComparison(List<String> slugs, boolean arabic) {
        Map<String, ProductDocument> directBySlug = new HashMap<>();
        for (ProductDocument doc : productRepository.findBySlugIn(slugs)) {
            if (doc != null && doc.getSlug() != null) {
                directBySlug.put(doc.getSlug(), doc);
            }
        }

        Map<String, ProductDocument> resolvedByRequestedSlug = new LinkedHashMap<>();
        Map<String, String> resolvedRedirects = new LinkedHashMap<>();
        List<String> droppedSlugs = new ArrayList<>();

        for (String requested : slugs) {
            ProductDocument doc = directBySlug.get(requested);
            if (doc != null) {
                resolvedByRequestedSlug.put(requested, doc);
                continue;
            }
            Optional<ProductDocument> redirected = productRepository.findByPreviousSlugsContaining(requested);
            if (redirected.isPresent() && redirected.get().getSlug() != null) {
                ProductDocument target = redirected.get();
                resolvedRedirects.put(requested, target.getSlug());
                resolvedByRequestedSlug.put(requested, target);
            } else {
                droppedSlugs.add(requested);
            }
        }

        if (resolvedByRequestedSlug.isEmpty()) {
            return new ProductComparisonDto(List.of(), List.of(), false, droppedSlugs, resolvedRedirects);
        }

        Map<String, CategoryDocument> categoryMap = new HashMap<>();
        for (CategoryDocument cat : categoryRepository.findAll()) {
            categoryMap.put(cat.getId(), cat);
        }

        Set<String> brandIds = resolvedByRequestedSlug.values().stream()
                .map(ProductDocument::getBrandId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, BrandDocument> brandMap = new HashMap<>();
        if (!brandIds.isEmpty()) {
            for (BrandDocument brand : brandRepository.findAllById(brandIds)) {
                brandMap.put(brand.getId(), brand);
            }
        }

        List<ProductDocument> visibleDocs = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        for (Map.Entry<String, ProductDocument> entry : resolvedByRequestedSlug.entrySet()) {
            String requestedSlug = entry.getKey();
            ProductDocument doc = entry.getValue();
            if (!isVisibleProduct(doc, categoryMap, brandMap)) {
                droppedSlugs.add(requestedSlug);
                resolvedRedirects.remove(requestedSlug);
                continue;
            }
            if (seenIds.add(doc.getId())) {
                visibleDocs.add(doc);
            }
        }

        if (visibleDocs.isEmpty()) {
            return new ProductComparisonDto(List.of(), List.of(), false, droppedSlugs, resolvedRedirects);
        }

        Set<String> templateIds = visibleDocs.stream()
                .map(ProductDocument::getSpecTemplateId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());
        Map<String, SpecTemplateDocument> templateMap = new HashMap<>();
        if (!templateIds.isEmpty()) {
            for (SpecTemplateDocument tpl : specTemplateRepository.findAllById(templateIds)) {
                templateMap.put(tpl.getId(), tpl);
            }
        }

        List<ComparedProductDto> products = visibleDocs.stream()
                .map(doc -> toComparedProduct(doc, arabic, categoryMap, brandMap))
                .toList();

        Set<String> distinctTemplateKeys = visibleDocs.stream()
                .map(doc -> (doc.getSpecTemplateId() != null && !doc.getSpecTemplateId().isBlank())
                        ? doc.getSpecTemplateId()
                        : String.valueOf(doc.getCategoryId()))
                .collect(Collectors.toSet());
        boolean categoryMismatchWarning = visibleDocs.size() >= 2 && distinctTemplateKeys.size() > 1;

        List<ComparisonSpecGroupDto> specGroups = buildSpecGroups(visibleDocs, templateMap, arabic);

        return new ProductComparisonDto(
                products,
                specGroups,
                categoryMismatchWarning,
                droppedSlugs,
                resolvedRedirects
        );
    }

    private boolean isVisibleProduct(
            ProductDocument doc,
            Map<String, CategoryDocument> categoryMap,
            Map<String, BrandDocument> brandMap
    ) {
        if (doc == null || doc.getStatus() != ProductStatus.PUBLISHED) {
            return false;
        }
        BrandDocument brand = brandMap.get(doc.getBrandId());
        if (brand == null || !brand.isActive()) {
            return false;
        }
        CategoryDocument category = categoryMap.get(doc.getCategoryId());
        return ProductProjectionSupport.isCategoryHierarchyActive(category, categoryMap);
    }

    private ComparedProductDto toComparedProduct(
            ProductDocument doc,
            boolean arabic,
            Map<String, CategoryDocument> categoryMap,
            Map<String, BrandDocument> brandMap
    ) {
        CategoryDocument cat = categoryMap.get(doc.getCategoryId());
        BrandDocument brand = brandMap.get(doc.getBrandId());
        List<ProductVariant> activeVariants = ProductProjectionSupport.activeVariantsOf(doc);
        ProductProjectionSupport.PricingMeta pricing = ProductProjectionSupport.computePricingMeta(doc, activeVariants);
        RatingSummary rating = doc.getRatingSummary() == null ? RatingSummary.empty() : doc.getRatingSummary();

        return new ComparedProductDto(
                doc.getId(),
                doc.getSlug(),
                arabic ? CatalogValidationSupport.fallbackText(doc.getNameAr(), doc.getNameEn()) : doc.getNameEn(),
                brand == null
                        ? ""
                        : (arabic ? CatalogValidationSupport.fallbackText(brand.getNameAr(), brand.getNameEn()) : brand.getNameEn()),
                cat == null
                        ? ""
                        : (arabic ? CatalogValidationSupport.fallbackText(cat.getNameAr(), cat.getNameEn()) : cat.getNameEn()),
                cat == null ? "" : cat.getSlug(),
                doc.getSpecTemplateId(),
                doc.getModelNumber(),
                ProductProjectionSupport.resolvePrimaryImageUrl(doc, mediaStorageService),
                pricing.minPrice(),
                pricing.maxPrice(),
                pricing.compareAtPrice(),
                pricing.discountPercent(),
                doc.isInStock(),
                rating.getAverageRating(),
                rating.getReviewCount(),
                formatWarrantySummary(doc.getWarranty(), arabic),
                buildVariantOptionsSummary(activeVariants, arabic)
        );
    }

    private String formatWarrantySummary(ProductWarranty warranty, boolean arabic) {
        if (warranty == null || warranty.getDurationMonths() == null || warranty.getDurationMonths() <= 0) {
            return null;
        }
        int months = warranty.getDurationMonths();
        WarrantyType type = warranty.getType() == null ? WarrantyType.MANUFACTURER : warranty.getType();
        String typeLabel = switch (type) {
            case MANUFACTURER -> arabic ? "رسمي" : "Official";
            case EXTENDED -> arabic ? "ممتد" : "Extended";
            case DISTRIBUTOR -> arabic ? "الموزع" : "Distributor";
        };
        if (arabic) {
            return "ضمان " + typeLabel + " " + months + " شهر";
        }
        return months + " Months " + typeLabel;
    }

    private Map<String, List<String>> buildVariantOptionsSummary(List<ProductVariant> activeVariants, boolean arabic) {
        Map<String, LinkedHashSet<String>> grouped = new LinkedHashMap<>();
        for (ProductVariant variant : activeVariants) {
            if (variant.getOptions() == null) {
                continue;
            }
            for (VariantOption opt : variant.getOptions()) {
                if (opt == null) {
                    continue;
                }
                String name = arabic
                        ? CatalogValidationSupport.fallbackText(opt.getNameAr(), opt.getNameEn())
                        : CatalogValidationSupport.fallbackText(opt.getNameEn(), opt.getNameAr());
                String value = arabic
                        ? CatalogValidationSupport.fallbackText(opt.getValueAr(), opt.getValueEn())
                        : CatalogValidationSupport.fallbackText(opt.getValueEn(), opt.getValueAr());
                if (name.isBlank() || value.isBlank()) {
                    continue;
                }
                grouped.computeIfAbsent(name.trim(), k -> new LinkedHashSet<>()).add(value.trim());
            }
        }
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Map.Entry<String, LinkedHashSet<String>> entry : grouped.entrySet()) {
            result.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        return result;
    }

    private List<ComparisonSpecGroupDto> buildSpecGroups(
            List<ProductDocument> docs,
            Map<String, SpecTemplateDocument> templateMap,
            boolean arabic
    ) {
        Map<String, String> keyToGroupLabel = new LinkedHashMap<>();
        Map<String, SpecFieldDefinition> keyToField = new LinkedHashMap<>();
        Map<String, Map<String, SpecOption>> keyToOptions = new HashMap<>();

        List<String> orderedTemplateIds = new ArrayList<>();
        Set<String> seenTemplates = new HashSet<>();
        for (ProductDocument doc : docs) {
            String tplId = doc.getSpecTemplateId();
            if (tplId != null && !tplId.isBlank() && seenTemplates.add(tplId)) {
                orderedTemplateIds.add(tplId);
            }
        }

        for (String tplId : orderedTemplateIds) {
            SpecTemplateDocument tpl = templateMap.get(tplId);
            if (tpl == null || tpl.getFields() == null || tpl.getFields().isEmpty()) {
                continue;
            }
            List<SpecFieldDefinition> sortedFields = tpl.getFields().stream()
                    .filter(Objects::nonNull)
                    .sorted(Comparator.comparingInt(SpecFieldDefinition::getSortOrder))
                    .toList();
            boolean hasAnyComparable = sortedFields.stream().anyMatch(SpecFieldDefinition::isComparable);
            List<SpecFieldDefinition> selected = hasAnyComparable
                    ? sortedFields.stream().filter(SpecFieldDefinition::isComparable).toList()
                    : sortedFields;

            for (SpecFieldDefinition field : selected) {
                if (field.getKey() == null || field.getKey().isBlank()) {
                    continue;
                }
                String key = field.getKey();
                if (field.getAllowedValues() != null && !field.getAllowedValues().isEmpty()) {
                    Map<String, SpecOption> optMap = keyToOptions.computeIfAbsent(key, k -> new HashMap<>());
                    for (SpecOption opt : field.getAllowedValues()) {
                        if (opt != null && opt.getValue() != null) {
                            optMap.putIfAbsent(opt.getValue().trim().toLowerCase(Locale.ROOT), opt);
                        }
                    }
                }
                if (keyToField.containsKey(key)) {
                    continue;
                }
                String groupLabel = arabic
                        ? CatalogValidationSupport.fallbackText(field.getGroupAr(), field.getGroupEn())
                        : CatalogValidationSupport.fallbackText(field.getGroupEn(), field.getGroupAr());
                if (groupLabel.isBlank()) {
                    groupLabel = arabic ? "عام" : "General";
                }
                keyToField.put(key, field);
                keyToGroupLabel.put(key, groupLabel);
            }
        }

        Map<String, List<ComparisonSpecRowDto>> groupedRows = new LinkedHashMap<>();
        for (Map.Entry<String, SpecFieldDefinition> entry : keyToField.entrySet()) {
            String key = entry.getKey();
            SpecFieldDefinition field = entry.getValue();
            SpecFieldType dataType = field.getDataType() == null ? SpecFieldType.TEXT : field.getDataType();
            String label = arabic
                    ? CatalogValidationSupport.fallbackText(field.getLabelAr(), field.getLabelEn())
                    : CatalogValidationSupport.fallbackText(field.getLabelEn(), field.getLabelAr());
            String unit = arabic
                    ? CatalogValidationSupport.fallbackText(field.getUnitAr(), field.getUnitEn())
                    : CatalogValidationSupport.fallbackText(field.getUnitEn(), field.getUnitAr());
            Map<String, SpecOption> optionLookup = keyToOptions.getOrDefault(key, Map.of());

            List<ComparisonSpecValueDto> values = new ArrayList<>(docs.size());
            Set<String> canonicalTokens = new HashSet<>();
            int presentCount = 0;

            for (ProductDocument doc : docs) {
                Object rawValue = doc.getSpecs() == null ? null : doc.getSpecs().get(key);
                if (isMissingValue(rawValue)) {
                    values.add(new ComparisonSpecValueDto(MISSING_DISPLAY, null, true));
                    canonicalTokens.add(MISSING_CANONICAL);
                } else {
                    presentCount++;
                    String display = formatSpecDisplay(rawValue, dataType, unit, optionLookup, arabic);
                    Object normalizedRaw = normalizeRawValue(rawValue, dataType);
                    values.add(new ComparisonSpecValueDto(display, normalizedRaw, false));
                    canonicalTokens.add(canonicalizeValue(rawValue, dataType));
                }
            }

            boolean hasDifference = docs.size() >= 2 && presentCount > 0 && canonicalTokens.size() > 1;
            ComparisonSpecRowDto row = new ComparisonSpecRowDto(
                    key,
                    label.isBlank() ? key : label,
                    unit.isBlank() ? null : unit,
                    dataType.name(),
                    hasDifference,
                    values
            );
            groupedRows.computeIfAbsent(keyToGroupLabel.get(key), k -> new ArrayList<>()).add(row);
        }

        List<ComparisonSpecGroupDto> groups = new ArrayList<>();
        for (Map.Entry<String, List<ComparisonSpecRowDto>> entry : groupedRows.entrySet()) {
            groups.add(new ComparisonSpecGroupDto(entry.getKey(), entry.getValue()));
        }
        return groups;
    }

    private boolean isMissingValue(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof String s) {
            return s.isBlank();
        }
        if (value instanceof Collection<?> col) {
            return col.isEmpty();
        }
        return false;
    }

    private Object normalizeRawValue(Object rawValue, SpecFieldType dataType) {
        if (dataType == SpecFieldType.NUMBER) {
            BigDecimal bd = tryParseDecimal(rawValue);
            if (bd != null) {
                BigDecimal stripped = bd.stripTrailingZeros();
                return stripped.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO : stripped;
            }
        }
        if (dataType == SpecFieldType.BOOLEAN) {
            Boolean bool = tryParseBoolean(rawValue);
            if (bool != null) {
                return bool;
            }
        }
        return rawValue;
    }

    private String canonicalizeValue(Object rawValue, SpecFieldType dataType) {
        return switch (dataType) {
            case NUMBER -> {
                BigDecimal bd = tryParseDecimal(rawValue);
                if (bd != null) {
                    BigDecimal stripped = bd.stripTrailingZeros();
                    yield "NUM:" + (stripped.compareTo(BigDecimal.ZERO) == 0 ? "0" : stripped.toPlainString());
                }
                yield "STR:" + String.valueOf(rawValue).trim().toLowerCase(Locale.ROOT);
            }
            case BOOLEAN -> {
                Boolean bool = tryParseBoolean(rawValue);
                yield bool != null ? "BOOL:" + bool : "STR:" + String.valueOf(rawValue).trim().toLowerCase(Locale.ROOT);
            }
            case MULTI_ENUM -> {
                TreeSet<String> sorted = new TreeSet<>();
                if (rawValue instanceof Collection<?> col) {
                    for (Object item : col) {
                        if (item != null && !String.valueOf(item).isBlank()) {
                            sorted.add(String.valueOf(item).trim().toLowerCase(Locale.ROOT));
                        }
                    }
                } else {
                    for (String part : String.valueOf(rawValue).split(",")) {
                        if (!part.isBlank()) {
                            sorted.add(part.trim().toLowerCase(Locale.ROOT));
                        }
                    }
                }
                yield "MULTI:" + String.join("|", sorted);
            }
            case ENUM, TEXT -> "STR:" + String.valueOf(rawValue).trim().toLowerCase(Locale.ROOT);
        };
    }

    private String formatSpecDisplay(
            Object rawValue,
            SpecFieldType dataType,
            String unit,
            Map<String, SpecOption> optionLookup,
            boolean arabic
    ) {
        return switch (dataType) {
            case NUMBER -> {
                BigDecimal bd = tryParseDecimal(rawValue);
                String numStr = bd != null
                        ? (bd.compareTo(BigDecimal.ZERO) == 0 ? "0" : bd.stripTrailingZeros().toPlainString())
                        : String.valueOf(rawValue).trim();
                yield unit.isBlank() ? numStr : numStr + " " + unit;
            }
            case BOOLEAN -> {
                Boolean bool = tryParseBoolean(rawValue);
                if (bool == null) {
                    yield String.valueOf(rawValue).trim();
                }
                yield bool ? (arabic ? "نعم" : "Yes") : (arabic ? "لا" : "No");
            }
            case ENUM -> resolveOptionLabel(String.valueOf(rawValue), optionLookup, arabic);
            case MULTI_ENUM -> {
                List<String> labels = new ArrayList<>();
                if (rawValue instanceof Collection<?> col) {
                    for (Object item : col) {
                        if (item != null && !String.valueOf(item).isBlank()) {
                            labels.add(resolveOptionLabel(String.valueOf(item), optionLookup, arabic));
                        }
                    }
                } else {
                    for (String part : String.valueOf(rawValue).split(",")) {
                        if (!part.isBlank()) {
                            labels.add(resolveOptionLabel(part, optionLookup, arabic));
                        }
                    }
                }
                yield labels.isEmpty() ? MISSING_DISPLAY : String.join(", ", labels);
            }
            case TEXT -> {
                String str = String.valueOf(rawValue).trim();
                if (!unit.isBlank() && !str.toLowerCase(Locale.ROOT).endsWith(unit.toLowerCase(Locale.ROOT))) {
                    yield str + " " + unit;
                }
                yield str;
            }
        };
    }

    private String resolveOptionLabel(String raw, Map<String, SpecOption> optionLookup, boolean arabic) {
        String trimmed = raw.trim();
        SpecOption opt = optionLookup.get(trimmed.toLowerCase(Locale.ROOT));
        if (opt == null) {
            return trimmed;
        }
        String label = arabic
                ? CatalogValidationSupport.fallbackText(opt.getLabelAr(), opt.getLabelEn())
                : CatalogValidationSupport.fallbackText(opt.getLabelEn(), opt.getLabelAr());
        return label.isBlank() ? trimmed : label;
    }

    private BigDecimal tryParseDecimal(Object raw) {
        if (raw instanceof BigDecimal bd) {
            return bd;
        }
        if (raw instanceof Number num) {
            try {
                return new BigDecimal(num.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Boolean tryParseBoolean(Object raw) {
        if (raw instanceof Boolean b) {
            return b;
        }
        String str = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(str) || "yes".equals(str) || "1".equals(str)) {
            return Boolean.TRUE;
        }
        if ("false".equals(str) || "no".equals(str) || "0".equals(str)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private ProductComparisonDto reorderForCaller(ProductComparisonDto dto, List<String> requestedSlugs) {
        if (dto.products().size() <= 1) {
            return dto;
        }
        Map<String, Integer> slugToIndex = new HashMap<>();
        for (int i = 0; i < dto.products().size(); i++) {
            slugToIndex.put(dto.products().get(i).slug(), i);
        }
        List<Integer> order = new ArrayList<>();
        Set<Integer> seenIndices = new HashSet<>();
        for (String reqSlug : requestedSlugs) {
            String canonical = dto.resolvedRedirects().getOrDefault(reqSlug, reqSlug);
            Integer idx = slugToIndex.get(canonical);
            if (idx != null && seenIndices.add(idx)) {
                order.add(idx);
            }
        }
        if (order.isEmpty()) {
            return dto;
        }
        boolean alreadyInOrder = order.size() == dto.products().size();
        if (alreadyInOrder) {
            for (int i = 0; i < order.size(); i++) {
                if (order.get(i) != i) {
                    alreadyInOrder = false;
                    break;
                }
            }
            if (alreadyInOrder) {
                return dto;
            }
        }

        List<ComparedProductDto> reorderedProducts = order.stream()
                .map(dto.products()::get)
                .toList();
        List<ComparisonSpecGroupDto> reorderedGroups = dto.specGroups().stream()
                .map(group -> new ComparisonSpecGroupDto(
                        group.groupLabel(),
                        group.rows().stream()
                                .map(row -> new ComparisonSpecRowDto(
                                        row.key(),
                                        row.label(),
                                        row.unit(),
                                        row.dataType(),
                                        row.hasDifference(),
                                        order.stream().map(row.values()::get).toList()
                                ))
                                .toList()
                ))
                .toList();
        return new ProductComparisonDto(
                reorderedProducts,
                reorderedGroups,
                dto.categoryMismatchWarning(),
                dto.droppedSlugs(),
                dto.resolvedRedirects()
        );
    }
}
