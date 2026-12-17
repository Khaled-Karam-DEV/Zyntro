package com.zyntro.api.search.service;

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
import com.zyntro.api.search.dto.FacetOptionDto;
import com.zyntro.api.search.dto.SearchCategoryContextDto;
import com.zyntro.api.search.dto.SpecFacetDto;
import com.zyntro.api.search.util.SearchTextNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Shared search request parsing, category/template resolution, spec filter validation, and facet assembly. */
@Component
@RequiredArgsConstructor
public class SearchCriteriaSupport {

    public static final int MAX_PAGE = 500;
    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 48;
    public static final int MAX_BRAND_FILTERS = 20;
    public static final int MAX_SPEC_FILTERS = 15;
    public static final int MAX_SPEC_VALUES_PER_FILTER = 20;

    private static final String SPEC_PREFIX = "spec.";
    private static final String SPEC_MIN_PREFIX = "specMin.";
    private static final String SPEC_MAX_PREFIX = "specMax.";

    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final SpecTemplateRepository specTemplateRepository;
    private final ProductIndexMapper productIndexMapper;

    public ParsedSearchRequest parseSearchRequest(
            String rawQuery,
            String rawCategory,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStock,
            Boolean discounted,
            BigDecimal minRating,
            String rawSort,
            String rawLocale,
            int rawPage,
            int rawSize,
            MultiValueMap<String, String> allParams
    ) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        String displayQuery = SearchTextNormalizer.sanitizeRawQuery(rawQuery);
        String normalizedQuery = SearchTextNormalizer.normalizeQueryForSearch(rawQuery);
        String sort = normalizeSortKey(rawSort, !normalizedQuery.isEmpty());
        int page = Math.max(0, Math.min(rawPage, MAX_PAGE));
        int size = rawSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(rawSize, MAX_PAGE_SIZE);

        validatePriceAndRatingBounds(minPrice, maxPrice, minRating);

        Set<String> brandSlugs = parseBrandSlugs(allParams);
        RawSpecParams rawSpecParams = parseRawSpecParams(allParams);

        List<CategoryDocument> allCategories = categoryRepository.findAll();
        Map<String, CategoryDocument> allCategoriesById = allCategories.stream()
                .collect(Collectors.toMap(CategoryDocument::getId, c -> c));

        List<BrandDocument> activeBrands = brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc();
        Map<String, BrandDocument> activeBrandsById = activeBrands.stream()
                .collect(Collectors.toMap(BrandDocument::getId, b -> b));

        Map<String, SpecTemplateDocument> activeTemplatesById = specTemplateRepository.findAll().stream()
                .filter(SpecTemplateDocument::isActive)
                .collect(Collectors.toMap(SpecTemplateDocument::getId, t -> t));

        String requestedCatSlug = normalizeOptionalSlug(rawCategory);
        CategoryDocument resolvedCategory = null;
        SearchCategoryContextDto categoryContext = null;
        SpecTemplateDocument effectiveTemplate = null;
        boolean unknownOrInactiveCategory = false;

        if (requestedCatSlug != null) {
            resolvedCategory = allCategories.stream()
                    .filter(c -> requestedCatSlug.equals(c.getSlug()))
                    .findFirst()
                    .or(() -> allCategories.stream()
                            .filter(c -> c.getPreviousSlugs() != null && c.getPreviousSlugs().contains(requestedCatSlug))
                            .findFirst())
                    .orElse(null);

            if (resolvedCategory == null || !productIndexMapper.isCategoryHierarchyActive(resolvedCategory, allCategoriesById)) {
                unknownOrInactiveCategory = true;
                resolvedCategory = null;
            } else {
                ProductIndexMapper.ResolvedTemplateContext resolvedTmpl = productIndexMapper
                        .resolveEffectiveTemplate(resolvedCategory, allCategoriesById, activeTemplatesById)
                        .orElse(null);
                effectiveTemplate = resolvedTmpl == null ? null : resolvedTmpl.template();
                CategoryDocument parentCat = resolvedCategory.getParentId() == null
                        ? null
                        : allCategoriesById.get(resolvedCategory.getParentId());

                boolean hasMixedChildTemplates = detectMixedChildTemplates(
                        resolvedCategory,
                        effectiveTemplate == null ? null : effectiveTemplate.getId(),
                        allCategories,
                        allCategoriesById,
                        activeTemplatesById
                );

                String templateName = effectiveTemplate == null
                        ? null
                        : (arabic ? fallbackText(effectiveTemplate.getNameAr(), effectiveTemplate.getNameEn())
                                : effectiveTemplate.getNameEn());

                categoryContext = new SearchCategoryContextDto(
                        resolvedCategory.getSlug(),
                        arabic ? fallbackText(resolvedCategory.getNameAr(), resolvedCategory.getNameEn())
                                : resolvedCategory.getNameEn(),
                        parentCat == null ? null : parentCat.getSlug(),
                        templateName,
                        resolvedTmpl == null ? null : resolvedTmpl.inheritedFromCategorySlug(),
                        hasMixedChildTemplates
                );
            }
        }

        List<SpecFieldDefinition> filterableSpecFields = extractFilterableFields(effectiveTemplate);
        List<ValidatedSpecFilter> validatedSpecs = validateSpecFilters(filterableSpecFields, rawSpecParams);

        boolean impossiblePriceRange = minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0;
        boolean impossibleSpecRange = validatedSpecs.stream().anyMatch(ValidatedSpecFilter::impossibleRange);

        return new ParsedSearchRequest(
                displayQuery,
                normalizedQuery,
                locale,
                arabic,
                sort,
                page,
                size,
                resolvedCategory,
                categoryContext,
                unknownOrInactiveCategory,
                brandSlugs,
                minPrice,
                maxPrice,
                Boolean.TRUE.equals(inStock),
                Boolean.TRUE.equals(discounted),
                minRating,
                filterableSpecFields,
                validatedSpecs,
                impossiblePriceRange || impossibleSpecRange,
                allCategories,
                allCategoriesById,
                activeBrands,
                activeBrandsById,
                activeTemplatesById
        );
    }

    private void validatePriceAndRatingBounds(BigDecimal minPrice, BigDecimal maxPrice, BigDecimal minRating) {
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new AppException("INVALID_PRICE_FILTER", "minPrice must be zero or positive.", HttpStatus.BAD_REQUEST);
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new AppException("INVALID_PRICE_FILTER", "maxPrice must be zero or positive.", HttpStatus.BAD_REQUEST);
        }
        if (minRating != null
                && (minRating.compareTo(BigDecimal.ONE) < 0 || minRating.compareTo(BigDecimal.valueOf(5)) > 0)) {
            throw new AppException("INVALID_RATING_FILTER", "minRating must be between 1 and 5.", HttpStatus.BAD_REQUEST);
        }
    }

    private Set<String> parseBrandSlugs(MultiValueMap<String, String> allParams) {
        if (allParams == null) {
            return Set.of();
        }
        List<String> rawValues = allParams.get("brand");
        if (rawValues == null || rawValues.isEmpty()) {
            return Set.of();
        }
        Set<String> slugs = new LinkedHashSet<>();
        for (String entry : rawValues) {
            if (entry == null) {
                continue;
            }
            for (String token : entry.split(",")) {
                String clean = CatalogValidationSupport.cleanOptionalText(token);
                if (clean != null) {
                    slugs.add(CatalogValidationSupport.normalizeSlug(clean));
                    if (slugs.size() > MAX_BRAND_FILTERS) {
                        throw new AppException(
                                "INVALID_SEARCH_FILTER",
                                "At most " + MAX_BRAND_FILTERS + " brand filters may be applied.",
                                HttpStatus.BAD_REQUEST
                        );
                    }
                }
            }
        }
        return Set.copyOf(slugs);
    }

    private RawSpecParams parseRawSpecParams(MultiValueMap<String, String> allParams) {
        Map<String, List<String>> discreteValues = new LinkedHashMap<>();
        Map<String, String> minBounds = new LinkedHashMap<>();
        Map<String, String> maxBounds = new LinkedHashMap<>();
        Set<String> distinctKeys = new LinkedHashSet<>();

        if (allParams != null) {
            for (Map.Entry<String, List<String>> entry : allParams.entrySet()) {
                String paramName = entry.getKey();
                if (paramName == null) {
                    continue;
                }
                if (paramName.startsWith(SPEC_PREFIX) && paramName.length() > SPEC_PREFIX.length()) {
                    String key = paramName.substring(SPEC_PREFIX.length()).trim();
                    List<String> tokens = splitAndCleanTokens(entry.getValue());
                    if (!tokens.isEmpty()) {
                        if (tokens.size() > MAX_SPEC_VALUES_PER_FILTER) {
                            throw new AppException(
                                    "INVALID_SEARCH_FILTER",
                                    "Spec filter '" + key + "' cannot exceed " + MAX_SPEC_VALUES_PER_FILTER + " values.",
                                    HttpStatus.BAD_REQUEST
                            );
                        }
                        discreteValues.put(key, tokens);
                        distinctKeys.add(key);
                    }
                } else if (paramName.startsWith(SPEC_MIN_PREFIX) && paramName.length() > SPEC_MIN_PREFIX.length()) {
                    String key = paramName.substring(SPEC_MIN_PREFIX.length()).trim();
                    String val = firstNonBlank(entry.getValue());
                    if (val != null) {
                        minBounds.put(key, val);
                        distinctKeys.add(key);
                    }
                } else if (paramName.startsWith(SPEC_MAX_PREFIX) && paramName.length() > SPEC_MAX_PREFIX.length()) {
                    String key = paramName.substring(SPEC_MAX_PREFIX.length()).trim();
                    String val = firstNonBlank(entry.getValue());
                    if (val != null) {
                        maxBounds.put(key, val);
                        distinctKeys.add(key);
                    }
                }
            }
        }

        if (distinctKeys.size() > MAX_SPEC_FILTERS) {
            throw new AppException(
                    "INVALID_SEARCH_FILTER",
                    "At most " + MAX_SPEC_FILTERS + " specification filters may be applied.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return new RawSpecParams(discreteValues, minBounds, maxBounds);
    }

    private List<ValidatedSpecFilter> validateSpecFilters(
            List<SpecFieldDefinition> filterableFields,
            RawSpecParams raw
    ) {
        if (filterableFields.isEmpty()) {
            return List.of();
        }
        Map<String, SpecFieldDefinition> byKey = filterableFields.stream()
                .collect(Collectors.toMap(SpecFieldDefinition::getKey, f -> f, (a, b) -> a, LinkedHashMap::new));

        Set<String> candidateKeys = new LinkedHashSet<>();
        candidateKeys.addAll(raw.discreteValues().keySet());
        candidateKeys.addAll(raw.minBounds().keySet());
        candidateKeys.addAll(raw.maxBounds().keySet());

        List<ValidatedSpecFilter> validated = new ArrayList<>();
        for (String key : candidateKeys) {
            SpecFieldDefinition field = byKey.get(key);
            if (field == null) {
                // Non-filterable or unknown keys for this category are safely ignored.
                continue;
            }
            List<String> rawVals = raw.discreteValues().getOrDefault(key, List.of());
            String rawMin = raw.minBounds().get(key);
            String rawMax = raw.maxBounds().get(key);

            switch (field.getDataType()) {
                case ENUM, MULTI_ENUM -> {
                    Map<String, String> canonicalByLower = new HashMap<>();
                    if (field.getAllowedValues() != null) {
                        for (SpecOption opt : field.getAllowedValues()) {
                            if (opt.getValue() != null) {
                                canonicalByLower.put(opt.getValue().toLowerCase(Locale.ROOT), opt.getValue());
                            }
                        }
                    }
                    Set<String> validValues = new LinkedHashSet<>();
                    for (String val : rawVals) {
                        String canonical = canonicalByLower.get(val.toLowerCase(Locale.ROOT));
                        if (canonical != null) {
                            validValues.add(canonical);
                        }
                    }
                    if (!validValues.isEmpty()) {
                        validated.add(new ValidatedSpecFilter(
                                field, List.copyOf(validValues), List.of(), null, null, false
                        ));
                    }
                }
                case BOOLEAN -> {
                    Set<String> boolStrings = new LinkedHashSet<>();
                    for (String val : rawVals) {
                        if ("true".equalsIgnoreCase(val)) {
                            boolStrings.add("true");
                        } else if ("false".equalsIgnoreCase(val)) {
                            boolStrings.add("false");
                        }
                    }
                    if (!boolStrings.isEmpty()) {
                        validated.add(new ValidatedSpecFilter(
                                field, List.copyOf(boolStrings), List.of(), null, null, false
                        ));
                    }
                }
                case NUMBER -> {
                    List<BigDecimal> discreteNums = new ArrayList<>();
                    Set<String> selectedStrings = new LinkedHashSet<>();
                    for (String val : rawVals) {
                        BigDecimal bd = parseSpecNumber(key, val);
                        discreteNums.add(bd);
                        selectedStrings.add(formatBigDecimal(bd));
                    }
                    BigDecimal min = rawMin == null ? null : parseSpecNumber(key, rawMin);
                    BigDecimal max = rawMax == null ? null : parseSpecNumber(key, rawMax);
                    boolean impossible = min != null && max != null && min.compareTo(max) > 0;
                    if (!discreteNums.isEmpty() || min != null || max != null) {
                        validated.add(new ValidatedSpecFilter(
                                field, List.copyOf(selectedStrings), List.copyOf(discreteNums), min, max, impossible
                        ));
                    }
                }
                case TEXT -> {
                    // TEXT fields are never filterable facets.
                }
            }
        }
        return validated;
    }

    private BigDecimal parseSpecNumber(String key, String raw) {
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new AppException(
                    "INVALID_SEARCH_FILTER",
                    "Invalid numeric value for specification '" + key + "'.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private boolean detectMixedChildTemplates(
            CategoryDocument category,
            String ownEffectiveTemplateId,
            List<CategoryDocument> allCategories,
            Map<String, CategoryDocument> allCategoriesById,
            Map<String, SpecTemplateDocument> activeTemplatesById
    ) {
        Set<String> distinctChildTemplates = new LinkedHashSet<>();
        for (CategoryDocument candidate : allCategories) {
            if (candidate.getAncestors() == null || !candidate.getAncestors().contains(category.getId())) {
                continue;
            }
            if (!productIndexMapper.isCategoryHierarchyActive(candidate, allCategoriesById)) {
                continue;
            }
            String childTmplId = productIndexMapper
                    .resolveEffectiveTemplate(candidate, allCategoriesById, activeTemplatesById)
                    .map(ctx -> ctx.template().getId())
                    .orElse(null);
            if (!Objects.equals(ownEffectiveTemplateId, childTmplId)) {
                return true;
            }
            if (childTmplId != null) {
                distinctChildTemplates.add(childTmplId);
            }
        }
        return distinctChildTemplates.size() > 1;
    }

    private List<SpecFieldDefinition> extractFilterableFields(SpecTemplateDocument template) {
        if (template == null || template.getFields() == null) {
            return List.of();
        }
        return template.getFields().stream()
                .filter(f -> f.isFilterable() && f.getDataType() != null && f.getDataType() != SpecFieldType.TEXT)
                .sorted(Comparator.comparingInt(SpecFieldDefinition::getSortOrder))
                .toList();
    }

    public List<FacetOptionDto> buildCategoryFacets(
            List<CategoryDocument> allCategories,
            Map<String, CategoryDocument> allCategoriesById,
            Map<String, Long> categorySlugCounts,
            String selectedCategorySlug,
            boolean arabic
    ) {
        return allCategories.stream()
                .filter(cat -> productIndexMapper.isCategoryHierarchyActive(cat, allCategoriesById))
                .map(cat -> {
                    long count = categorySlugCounts.getOrDefault(cat.getSlug(), 0L);
                    boolean selected = Objects.equals(selectedCategorySlug, cat.getSlug());
                    return Map.entry(cat, new FacetOptionDto(
                            cat.getSlug(),
                            arabic ? fallbackText(cat.getNameAr(), cat.getNameEn()) : cat.getNameEn(),
                            count,
                            selected,
                            cat.getLevel()
                    ));
                })
                .filter(entry -> entry.getValue().count() > 0 || entry.getValue().selected())
                .sorted(Comparator
                        .<Map.Entry<CategoryDocument, FacetOptionDto>>comparingInt(e -> e.getKey().getLevel())
                        .thenComparingInt(e -> e.getKey().getSortOrder())
                        .thenComparing(e -> e.getValue().label()))
                .map(Map.Entry::getValue)
                .toList();
    }

    public List<FacetOptionDto> buildBrandFacets(
            List<BrandDocument> activeBrands,
            Map<String, Long> brandSlugCounts,
            Set<String> selectedBrandSlugs,
            boolean arabic
    ) {
        return activeBrands.stream()
                .map(brand -> {
                    long count = brandSlugCounts.getOrDefault(brand.getSlug(), 0L);
                    boolean selected = selectedBrandSlugs.contains(brand.getSlug());
                    return Map.entry(brand, new FacetOptionDto(
                            brand.getSlug(),
                            arabic ? fallbackText(brand.getNameAr(), brand.getNameEn()) : brand.getNameEn(),
                            count,
                            selected,
                            null
                    ));
                })
                .filter(entry -> entry.getValue().count() > 0 || entry.getValue().selected())
                .sorted(Comparator
                        .<Map.Entry<BrandDocument, FacetOptionDto>, Boolean>comparing(e -> e.getValue().selected()).reversed()
                        .thenComparing(Comparator.<Map.Entry<BrandDocument, FacetOptionDto>>comparingLong(e -> e.getValue().count()).reversed())
                        .thenComparingInt(e -> e.getKey().getSortOrder()))
                .map(Map.Entry::getValue)
                .toList();
    }

    public List<SpecFacetDto> buildSpecFacets(
            List<SpecFieldDefinition> filterableFields,
            List<ValidatedSpecFilter> activeSpecs,
            Map<String, Map<String, Long>> optionCountsByKey,
            Map<String, NumericStats> numericStatsByKey,
            boolean arabic
    ) {
        if (filterableFields.isEmpty()) {
            return List.of();
        }
        Map<String, ValidatedSpecFilter> activeByKey = activeSpecs.stream()
                .collect(Collectors.toMap(ValidatedSpecFilter::key, s -> s, (a, b) -> a));

        List<SpecFacetDto> result = new ArrayList<>(filterableFields.size());
        for (SpecFieldDefinition field : filterableFields) {
            String key = field.getKey();
            ValidatedSpecFilter active = activeByKey.get(key);
            List<String> selectedValues = active == null ? List.of() : active.selectedValues();
            BigDecimal selectedMin = active == null ? null : active.min();
            BigDecimal selectedMax = active == null ? null : active.max();
            Map<String, Long> counts = optionCountsByKey.getOrDefault(key, Map.of());

            String label = arabic ? fallbackText(field.getLabelAr(), field.getLabelEn()) : field.getLabelEn();
            String group = arabic ? fallbackText(field.getGroupAr(), field.getGroupEn()) : field.getGroupEn();
            String unit = arabic ? fallbackText(field.getUnitAr(), field.getUnitEn()) : field.getUnitEn();
            if (unit != null && unit.isBlank()) {
                unit = null;
            }

            List<FacetOptionDto> options = new ArrayList<>();
            BigDecimal minValue = field.getMinValue();
            BigDecimal maxValue = field.getMaxValue();

            switch (field.getDataType()) {
                case ENUM, MULTI_ENUM -> {
                    Set<String> selectedSet = Set.copyOf(selectedValues);
                    if (field.getAllowedValues() != null) {
                        for (SpecOption opt : field.getAllowedValues()) {
                            long count = counts.getOrDefault(opt.getValue(), 0L);
                            boolean selected = selectedSet.contains(opt.getValue());
                            if (opt.isDeprecated() && count == 0 && !selected) {
                                continue;
                            }
                            String optLabel = arabic
                                    ? fallbackText(opt.getLabelAr(), opt.getLabelEn())
                                    : opt.getLabelEn();
                            options.add(new FacetOptionDto(opt.getValue(), optLabel, count, selected, null));
                        }
                    }
                    minValue = null;
                    maxValue = null;
                }
                case BOOLEAN -> {
                    Set<String> selectedSet = Set.copyOf(selectedValues);
                    options.add(new FacetOptionDto(
                            "true", arabic ? "نعم" : "Yes", counts.getOrDefault("true", 0L), selectedSet.contains("true"), null
                    ));
                    options.add(new FacetOptionDto(
                            "false", arabic ? "لا" : "No", counts.getOrDefault("false", 0L), selectedSet.contains("false"), null
                    ));
                    minValue = null;
                    maxValue = null;
                }
                case NUMBER -> {
                    NumericStats stats = numericStatsByKey.get(key);
                    if (stats != null && stats.min() != null && stats.max() != null) {
                        minValue = stats.min();
                        maxValue = stats.max();
                    }
                    Set<String> selectedSet = Set.copyOf(selectedValues);
                    final String unitSuffix = unit;
                    List<Map.Entry<BigDecimal, Long>> sortedNums = new ArrayList<>();
                    for (Map.Entry<String, Long> e : counts.entrySet()) {
                        try {
                            sortedNums.add(Map.entry(new BigDecimal(e.getKey()), e.getValue()));
                        } catch (NumberFormatException ignored) {
                            // skip malformed count token
                        }
                    }
                    sortedNums.sort(Map.Entry.comparingByKey());
                    for (Map.Entry<BigDecimal, Long> e : sortedNums) {
                        String valStr = formatBigDecimal(e.getKey());
                        String optLabel = unitSuffix != null ? valStr + " " + unitSuffix : valStr;
                        options.add(new FacetOptionDto(valStr, optLabel, e.getValue(), selectedSet.contains(valStr), null));
                    }
                }
                case TEXT -> {
                    // never included
                }
            }

            result.add(new SpecFacetDto(
                    key,
                    label,
                    group,
                    field.getDataType(),
                    unit,
                    options,
                    minValue,
                    maxValue,
                    selectedValues,
                    selectedMin,
                    selectedMax
            ));
        }
        return result;
    }

    public static String formatBigDecimal(BigDecimal bd) {
        if (bd == null) {
            return null;
        }
        if (bd.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        BigDecimal stripped = bd.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0, RoundingMode.UNNECESSARY);
        }
        return stripped.toPlainString();
    }

    public static BigDecimal toCleanStatDecimal(Double val) {
        if (val == null || !Double.isFinite(val)) {
            return null;
        }
        if (val == Math.rint(val)) {
            return BigDecimal.valueOf((long) val.doubleValue());
        }
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
    }

    private String normalizeOptionalSlug(String raw) {
        String clean = CatalogValidationSupport.cleanOptionalText(raw);
        if (clean == null || "all".equalsIgnoreCase(clean)) {
            return null;
        }
        return CatalogValidationSupport.normalizeSlug(clean);
    }

    private String normalizeSortKey(String rawSort, boolean hasQuery) {
        String normalized = rawSort == null ? "" : rawSort.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "featured", "price_asc", "price_desc", "rating_desc", "newest" -> normalized;
            case "relevance" -> hasQuery ? "relevance" : "featured";
            default -> hasQuery ? "relevance" : "featured";
        };
    }

    private List<String> splitAndCleanTokens(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        Set<String> tokens = new LinkedHashSet<>();
        for (String entry : values) {
            if (entry == null) {
                continue;
            }
            for (String token : entry.split(",")) {
                String clean = CatalogValidationSupport.cleanOptionalText(token);
                if (clean != null) {
                    tokens.add(clean);
                }
            }
        }
        return List.copyOf(tokens);
    }

    private String firstNonBlank(List<String> values) {
        if (values == null) {
            return null;
        }
        for (String val : values) {
            String clean = CatalogValidationSupport.cleanOptionalText(val);
            if (clean != null) {
                return clean;
            }
        }
        return null;
    }

    private static String fallbackText(String primary, String secondary) {
        return (primary != null && !primary.isBlank()) ? primary : (secondary == null ? "" : secondary);
    }

    private record RawSpecParams(
            Map<String, List<String>> discreteValues,
            Map<String, String> minBounds,
            Map<String, String> maxBounds
    ) {
    }

    public record NumericStats(BigDecimal min, BigDecimal max) {
    }

    public record ValidatedSpecFilter(
            SpecFieldDefinition field,
            List<String> selectedValues,
            List<BigDecimal> discreteNumbers,
            BigDecimal min,
            BigDecimal max,
            boolean impossibleRange
    ) {
        public String key() {
            return field.getKey();
        }
    }

    public record ParsedSearchRequest(
            String displayQuery,
            String normalizedQuery,
            String locale,
            boolean arabic,
            String sort,
            int page,
            int size,
            CategoryDocument resolvedCategory,
            SearchCategoryContextDto categoryContext,
            boolean unknownOrInactiveCategory,
            Set<String> brandSlugs,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean inStock,
            boolean discounted,
            BigDecimal minRating,
            List<SpecFieldDefinition> filterableSpecFields,
            List<ValidatedSpecFilter> specFilters,
            boolean impossibleFilter,
            List<CategoryDocument> allCategories,
            Map<String, CategoryDocument> allCategoriesById,
            List<BrandDocument> activeBrands,
            Map<String, BrandDocument> activeBrandsById,
            Map<String, SpecTemplateDocument> activeTemplatesById
    ) {
        public Map<String, ValidatedSpecFilter> specFiltersByKey() {
            return specFilters.stream().collect(Collectors.toMap(
                    ValidatedSpecFilter::key, f -> f, (a, b) -> a, LinkedHashMap::new
            ));
        }
    }
}
