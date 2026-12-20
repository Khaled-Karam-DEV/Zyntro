package com.zyntro.api.search.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.product.dto.ProductCardDto;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.dto.FacetOptionDto;
import com.zyntro.api.search.dto.PriceRangeFacetDto;
import com.zyntro.api.search.dto.ProductSuggestDto;
import com.zyntro.api.search.dto.SearchFacetsDto;
import com.zyntro.api.search.dto.SearchResponseDto;
import com.zyntro.api.search.dto.SearchSuggestResponseDto;
import com.zyntro.api.search.dto.SimpleSuggestRefDto;
import com.zyntro.api.search.dto.SpecFacetDto;
import com.zyntro.api.search.service.SearchCriteriaSupport.NumericStats;
import com.zyntro.api.search.service.SearchCriteriaSupport.ParsedSearchRequest;
import com.zyntro.api.search.service.SearchCriteriaSupport.TaxonomySnapshot;
import com.zyntro.api.search.service.SearchCriteriaSupport.ValidatedSpecFilter;
import com.zyntro.api.search.typesense.TypesenseClient;
import com.zyntro.api.search.typesense.TypesenseModels.FacetCount;
import com.zyntro.api.search.typesense.TypesenseModels.FacetValueCount;
import com.zyntro.api.search.typesense.TypesenseModels.Hit;
import com.zyntro.api.search.typesense.TypesenseModels.MultiSearchResponse;
import com.zyntro.api.search.typesense.TypesenseModels.SearchResult;
import com.zyntro.api.search.typesense.TypesenseProductSchema;
import com.zyntro.api.search.util.SearchTextNormalizer;
import com.zyntro.api.observability.ZyntroMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Executes storefront product searches and typeahead suggestions via Typesense with MongoDB graceful fallback. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchQueryService {

    private static final String QUERY_BY_FIELDS =
            "nameSearch,nameEn,nameAr,modelNumber,skus,brandSearch,brandNameEn,brandNameAr,categorySearch,specSearch,descriptionSearch";
    private static final String QUERY_BY_WEIGHTS = "8,8,8,7,7,5,5,5,4,3,1";
    private static final String SUGGEST_QUERY_BY_FIELDS =
            "nameSearch,nameEn,nameAr,modelNumber,skus,brandSearch,brandNameEn,brandNameAr,categorySearch";
    private static final String SUGGEST_QUERY_BY_WEIGHTS = "8,8,8,7,7,5,5,5,4";
    private static final int MAX_FACET_VALUES = 100;

    private final SearchProperties searchProperties;
    private final TypesenseClient typesenseClient;
    private final SearchCriteriaSupport criteriaSupport;
    private final ProductIndexMapper productIndexMapper;
    private final MongoFallbackSearchService mongoFallbackSearchService;
    private ZyntroMetrics zyntroMetrics;

    @Autowired(required = false)
    void setZyntroMetrics(ZyntroMetrics zyntroMetrics) {
        this.zyntroMetrics = zyntroMetrics;
    }

    public SearchResponseDto search(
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
        long startNanos = System.nanoTime();
        ParsedSearchRequest req = criteriaSupport.parseSearchRequest(
                rawQuery, rawCategory, minPrice, maxPrice, inStock, discounted, minRating,
                rawSort, rawLocale, rawPage, rawSize, allParams
        );

        if (req.unknownOrInactiveCategory() || req.activeBrandsById().isEmpty()) {
            long elapsedMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
            return new SearchResponseDto(
                    List.of(),
                    req.page(),
                    req.size(),
                    0L,
                    0,
                    false,
                    req.page() > 0,
                    req.displayQuery(),
                    req.sort(),
                    elapsedMs,
                    false,
                    null,
                    SearchFacetsDto.empty(new PriceRangeFacetDto(null, null, req.minPrice(), req.maxPrice()))
            );
        }

        if (!searchProperties.isConfigured()) {
            if (zyntroMetrics != null) {
                zyntroMetrics.recordSearchQuery("mongo_fallback");
            }
            return mongoFallbackSearchService.search(req, startNanos);
        }

        try {
            SearchResponseDto result = executeTypesenseSearch(req, startNanos);
            if (zyntroMetrics != null) {
                zyntroMetrics.recordSearchQuery("typesense");
            }
            return result;
        } catch (RuntimeException ex) {
            log.warn("Typesense search failed, falling back to MongoDB: {}", ex.getMessage());
            if (zyntroMetrics != null) {
                zyntroMetrics.recordSearchQuery("mongo_fallback");
            }
            return mongoFallbackSearchService.search(req, startNanos);
        }
    }

    public SearchSuggestResponseDto suggest(String rawQuery, String rawLocale, int rawLimit) {
        String displayQuery = SearchTextNormalizer.sanitizeRawQuery(rawQuery);
        String normalizedQuery = SearchTextNormalizer.normalizeQueryForSearch(rawQuery);
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        int limit = rawLimit <= 0 ? 5 : Math.min(rawLimit, 8);

        if (normalizedQuery.isEmpty()) {
            return new SearchSuggestResponseDto("", List.of(), List.of(), List.of(), false);
        }

        if (!searchProperties.isConfigured()) {
            return mongoFallbackSearchService.suggest(displayQuery, normalizedQuery, arabic, limit);
        }

        try {
            Map<String, Object> search = new LinkedHashMap<>();
            search.put("collection", searchProperties.collectionAlias());
            search.put("q", normalizedQuery);
            search.put("query_by", SUGGEST_QUERY_BY_FIELDS);
            search.put("query_by_weights", SUGGEST_QUERY_BY_WEIGHTS);
            search.put("enable_typos_for_numerical_tokens", false);
            search.put("min_len_1typo", 4);
            search.put("min_len_2typo", 7);
            search.put("drop_tokens_threshold", 1);
            search.put("sort_by", "_text_match:desc,featured:desc,createdAtEpoch:desc");
            search.put("facet_by", "categoryPathSlugs,brandSlug");
            search.put("max_facet_values", 20);
            search.put("page", 1);
            search.put("per_page", limit);
            search.put("exclude_fields", "descriptionSearch,specSearch");

            MultiSearchResponse response = typesenseClient.multiSearch(List.of(search));
            if (response.results().isEmpty()) {
                return new SearchSuggestResponseDto(displayQuery, List.of(), List.of(), List.of(), false);
            }
            SearchResult result = response.results().get(0);
            List<ProductSuggestDto> products = result.hits() == null
                    ? List.of()
                    : result.hits().stream()
                    .filter(hit -> hit != null && hit.document() != null)
                    .map(hit -> productIndexMapper.toSuggestDto(hit.document(), arabic))
                    .toList();

            Map<String, FacetCount> facetsByName = indexFacetsByName(result.facetCounts());
            Map<String, Long> categoryFacetCounts = extractValueCounts(facetsByName.get("categoryPathSlugs"));
            Map<String, Long> brandFacetCounts = extractValueCounts(facetsByName.get("brandSlug"));

            TaxonomySnapshot taxonomy = criteriaSupport.loadTaxonomySnapshot();
            List<CategoryDocument> allCategories = taxonomy.allCategories();
            Map<String, CategoryDocument> categoriesById = taxonomy.allCategoriesById();
            List<BrandDocument> activeBrands = taxonomy.activeBrands();

            int maxTaxonomySuggests = Math.min(limit, 5);
            List<SimpleSuggestRefDto> categories = mongoFallbackSearchService.buildCategorySuggests(
                    normalizedQuery, arabic, allCategories, categoriesById, categoryFacetCounts, maxTaxonomySuggests
            );
            List<SimpleSuggestRefDto> brands = mongoFallbackSearchService.buildBrandSuggests(
                    normalizedQuery, arabic, activeBrands, brandFacetCounts, maxTaxonomySuggests
            );

            return new SearchSuggestResponseDto(displayQuery, products, categories, brands, false);
        } catch (RuntimeException ex) {
            log.warn("Typesense suggest failed, falling back to MongoDB: {}", ex.getMessage());
            return mongoFallbackSearchService.suggest(displayQuery, normalizedQuery, arabic, limit);
        }
    }

    private SearchResponseDto executeTypesenseSearch(ParsedSearchRequest req, long startNanos) {
        String alias = searchProperties.collectionAlias();
        String q = req.normalizedQuery().isEmpty() ? "*" : req.normalizedQuery();
        String sortBy = resolveTypesenseSort(req.sort(), !q.equals("*"));

        Map<String, ValidatedSpecFilter> activeSpecByKey = req.specFiltersByKey();
        List<String> mainFacetFields = new ArrayList<>();
        mainFacetFields.add("inStock");
        mainFacetFields.add("hasDiscount");
        if (req.resolvedCategory() == null) {
            mainFacetFields.add("categoryPathSlugs");
        }
        if (req.brandSlugs().isEmpty()) {
            mainFacetFields.add("brandSlug");
        }
        if (req.minPrice() == null && req.maxPrice() == null) {
            mainFacetFields.add("minPrice");
            mainFacetFields.add("maxPrice");
        }
        for (SpecFieldDefinition field : req.filterableSpecFields()) {
            if (!activeSpecByKey.containsKey(field.getKey())) {
                String specFieldName = TypesenseProductSchema.specFieldName(field);
                if (specFieldName != null) {
                    mainFacetFields.add(specFieldName);
                }
            }
        }

        List<Map<String, Object>> searches = new ArrayList<>();
        Map<String, Object> mainSearch = buildTypesenseSubQuery(
                alias,
                q,
                buildFilterBy(req, null),
                String.join(",", mainFacetFields),
                sortBy,
                req.page() + 1,
                req.impossibleFilter() ? 0 : req.size()
        );
        searches.add(mainSearch);

        int categoryDisjIdx = -1;
        if (req.resolvedCategory() != null) {
            categoryDisjIdx = searches.size();
            searches.add(buildTypesenseSubQuery(
                    alias, q, buildFilterBy(req, "category"), "categoryPathSlugs", null, 1, 0
            ));
        }

        int brandDisjIdx = -1;
        if (!req.brandSlugs().isEmpty()) {
            brandDisjIdx = searches.size();
            searches.add(buildTypesenseSubQuery(
                    alias, q, buildFilterBy(req, "brand"), "brandSlug", null, 1, 0
            ));
        }

        int priceDisjIdx = -1;
        if (req.minPrice() != null || req.maxPrice() != null) {
            priceDisjIdx = searches.size();
            searches.add(buildTypesenseSubQuery(
                    alias, q, buildFilterBy(req, "price"), "minPrice,maxPrice", null, 1, 0
            ));
        }

        Map<String, Integer> specDisjIndices = new LinkedHashMap<>();
        for (ValidatedSpecFilter spec : req.specFilters()) {
            String specFieldName = TypesenseProductSchema.specFieldName(spec.field());
            if (specFieldName != null) {
                specDisjIndices.put(spec.key(), searches.size());
                searches.add(buildTypesenseSubQuery(
                        alias, q, buildFilterBy(req, "spec:" + spec.key()), specFieldName, null, 1, 0
                ));
            }
        }

        MultiSearchResponse multiResponse = typesenseClient.multiSearch(searches);
        List<SearchResult> results = multiResponse.results();
        if (results.isEmpty()) {
            throw new IllegalStateException("Typesense multi_search returned zero result objects.");
        }

        SearchResult mainResult = results.get(0);
        Map<String, FacetCount> mainFacets = indexFacetsByName(mainResult.facetCounts());

        List<ProductCardDto> items = req.impossibleFilter() || mainResult.hits() == null
                ? List.of()
                : mainResult.hits().stream()
                .filter(hit -> hit != null && hit.document() != null)
                .map(Hit::document)
                .map(doc -> productIndexMapper.toCardDto(doc, req.arabic()))
                .toList();

        long totalItems = req.impossibleFilter() ? 0L : mainResult.found();
        int totalPages = req.size() == 0 ? 0 : (int) Math.ceil((double) totalItems / req.size());

        // Categories facet
        Map<String, FacetCount> catFacetsMap = categoryDisjIdx >= 0 && categoryDisjIdx < results.size()
                ? indexFacetsByName(results.get(categoryDisjIdx).facetCounts())
                : mainFacets;
        Map<String, Long> categorySlugCounts = extractValueCounts(catFacetsMap.get("categoryPathSlugs"));
        List<FacetOptionDto> categoryFacets = criteriaSupport.buildCategoryFacets(
                req.allCategories(),
                req.allCategoriesById(),
                categorySlugCounts,
                req.resolvedCategory() == null ? null : req.resolvedCategory().getSlug(),
                req.arabic()
        );

        // Brands facet
        Map<String, FacetCount> brandFacetsMap = brandDisjIdx >= 0 && brandDisjIdx < results.size()
                ? indexFacetsByName(results.get(brandDisjIdx).facetCounts())
                : mainFacets;
        Map<String, Long> brandSlugCounts = extractValueCounts(brandFacetsMap.get("brandSlug"));
        List<FacetOptionDto> brandFacets = criteriaSupport.buildBrandFacets(
                req.activeBrands(), brandSlugCounts, req.brandSlugs(), req.arabic()
        );

        // Price range facet
        Map<String, FacetCount> priceFacetsMap = priceDisjIdx >= 0 && priceDisjIdx < results.size()
                ? indexFacetsByName(results.get(priceDisjIdx).facetCounts())
                : mainFacets;
        FacetCount minPriceFacet = priceFacetsMap.get("minPrice");
        FacetCount maxPriceFacet = priceFacetsMap.get("maxPrice");
        BigDecimal priceMinBound = minPriceFacet != null && minPriceFacet.stats() != null
                ? SearchCriteriaSupport.toCleanStatDecimal(minPriceFacet.stats().min())
                : null;
        BigDecimal priceMaxBound = maxPriceFacet != null && maxPriceFacet.stats() != null
                ? SearchCriteriaSupport.toCleanStatDecimal(maxPriceFacet.stats().max())
                : null;
        PriceRangeFacetDto priceRange = new PriceRangeFacetDto(
                priceMinBound, priceMaxBound, req.minPrice(), req.maxPrice()
        );

        // Availability counts
        long inStockCount = req.impossibleFilter()
                ? 0L
                : extractValueCounts(mainFacets.get("inStock")).getOrDefault("true", 0L);
        long discountedCount = req.impossibleFilter()
                ? 0L
                : extractValueCounts(mainFacets.get("hasDiscount")).getOrDefault("true", 0L);

        // Dynamic spec facets
        Map<String, Map<String, Long>> specOptionCounts = new HashMap<>();
        Map<String, NumericStats> specNumericStats = new HashMap<>();
        for (SpecFieldDefinition field : req.filterableSpecFields()) {
            String fieldName = TypesenseProductSchema.specFieldName(field);
            if (fieldName == null) {
                continue;
            }
            Integer disjIdx = specDisjIndices.get(field.getKey());
            Map<String, FacetCount> sourceFacets = disjIdx != null && disjIdx < results.size()
                    ? indexFacetsByName(results.get(disjIdx).facetCounts())
                    : mainFacets;
            FacetCount fc = sourceFacets.get(fieldName);
            specOptionCounts.put(field.getKey(), extractValueCounts(fc));
            if (field.getDataType() == SpecFieldType.NUMBER && fc != null && fc.stats() != null) {
                BigDecimal minStat = SearchCriteriaSupport.toCleanStatDecimal(fc.stats().min());
                BigDecimal maxStat = SearchCriteriaSupport.toCleanStatDecimal(fc.stats().max());
                if (minStat != null && maxStat != null) {
                    specNumericStats.put(field.getKey(), new NumericStats(minStat, maxStat));
                }
            }
        }
        List<SpecFacetDto> specFacets = criteriaSupport.buildSpecFacets(
                req.filterableSpecFields(), req.specFilters(), specOptionCounts, specNumericStats, req.arabic()
        );

        long searchTimeMs = mainResult.searchTimeMs() > 0
                ? mainResult.searchTimeMs()
                : Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);

        return new SearchResponseDto(
                items,
                req.page(),
                req.size(),
                totalItems,
                totalPages,
                req.page() + 1 < totalPages,
                req.page() > 0,
                req.displayQuery(),
                req.sort(),
                searchTimeMs,
                false,
                req.categoryContext(),
                new SearchFacetsDto(categoryFacets, brandFacets, priceRange, inStockCount, discountedCount, specFacets)
        );
    }

    private Map<String, Object> buildTypesenseSubQuery(
            String collectionAlias,
            String q,
            String filterBy,
            String facetBy,
            String sortBy,
            int page,
            int perPage
    ) {
        Map<String, Object> sub = new LinkedHashMap<>();
        sub.put("collection", collectionAlias);
        sub.put("q", q);
        if ("*".equals(q)) {
            sub.put("query_by", "nameSearch");
        } else {
            sub.put("query_by", QUERY_BY_FIELDS);
            sub.put("query_by_weights", QUERY_BY_WEIGHTS);
            sub.put("enable_typos_for_numerical_tokens", false);
            sub.put("min_len_1typo", 4);
            sub.put("min_len_2typo", 7);
            sub.put("drop_tokens_threshold", 1);
        }
        if (filterBy != null && !filterBy.isBlank()) {
            sub.put("filter_by", filterBy);
        }
        if (facetBy != null && !facetBy.isBlank()) {
            sub.put("facet_by", facetBy);
            sub.put("max_facet_values", MAX_FACET_VALUES);
        }
        if (sortBy != null && !sortBy.isBlank()) {
            sub.put("sort_by", sortBy);
        }
        sub.put("page", page);
        sub.put("per_page", perPage);
        return sub;
    }

    String buildFilterBy(ParsedSearchRequest req, String omittedDimension) {
        List<String> clauses = new ArrayList<>();
        if (omittedDimension == null && req.impossibleFilter()) {
            clauses.add("minPrice:<0");
        }
        if (!"category".equals(omittedDimension) && req.resolvedCategory() != null) {
            clauses.add("categoryPathSlugs:=" + SearchTextNormalizer.escapeFilterValue(req.resolvedCategory().getSlug()));
        }
        if (!"brand".equals(omittedDimension) && !req.brandSlugs().isEmpty()) {
            String brandList = req.brandSlugs().stream()
                    .map(SearchTextNormalizer::escapeFilterValue)
                    .collect(Collectors.joining(","));
            clauses.add("brandSlug:=[" + brandList + "]");
        }
        if (!"price".equals(omittedDimension)) {
            if (req.minPrice() != null) {
                clauses.add("maxPrice:>=" + req.minPrice().toPlainString());
            }
            if (req.maxPrice() != null) {
                clauses.add("minPrice:<=" + req.maxPrice().toPlainString());
            }
        }
        if (req.inStock()) {
            clauses.add("inStock:=true");
        }
        if (req.discounted()) {
            clauses.add("hasDiscount:=true");
        }
        if (req.minRating() != null) {
            clauses.add("averageRating:>=" + req.minRating().toPlainString());
        }
        for (ValidatedSpecFilter spec : req.specFilters()) {
            if (("spec:" + spec.key()).equals(omittedDimension)) {
                continue;
            }
            String fieldName = TypesenseProductSchema.specFieldName(spec.field());
            if (fieldName == null) {
                continue;
            }
            switch (spec.field().getDataType()) {
                case ENUM, MULTI_ENUM -> {
                    String vals = spec.selectedValues().stream()
                            .map(SearchTextNormalizer::escapeFilterValue)
                            .collect(Collectors.joining(","));
                    clauses.add(fieldName + ":=[" + vals + "]");
                }
                case BOOLEAN -> {
                    Set<String> boolSet = new LinkedHashSet<>(spec.selectedValues());
                    if (boolSet.size() == 1) {
                        clauses.add(fieldName + ":=" + boolSet.iterator().next());
                    }
                }
                case NUMBER -> {
                    if (!spec.discreteNumbers().isEmpty()) {
                        String nums = spec.discreteNumbers().stream()
                                .map(SearchCriteriaSupport::formatBigDecimal)
                                .collect(Collectors.joining(","));
                        clauses.add(fieldName + ":=[" + nums + "]");
                    }
                    if (spec.min() != null) {
                        clauses.add(fieldName + ":>=" + spec.min().toPlainString());
                    }
                    if (spec.max() != null) {
                        clauses.add(fieldName + ":<=" + spec.max().toPlainString());
                    }
                }
                case TEXT -> { }
            }
        }
        return String.join(" && ", clauses);
    }

    String resolveTypesenseSort(String sortKey, boolean hasQuery) {
        return switch (sortKey) {
            case "relevance" -> hasQuery
                    ? "_text_match:desc,featured:desc,createdAtEpoch:desc"
                    : "featured:desc,createdAtEpoch:desc";
            case "newest" -> "createdAtEpoch:desc";
            case "price_asc" -> "minPrice:asc,featured:desc";
            case "price_desc" -> "minPrice:desc,featured:desc";
            case "rating_desc" -> "averageRating:desc,reviewCount:desc";
            default -> "featured:desc,createdAtEpoch:desc";
        };
    }

    private Map<String, FacetCount> indexFacetsByName(List<FacetCount> facetCounts) {
        if (facetCounts == null || facetCounts.isEmpty()) {
            return Map.of();
        }
        Map<String, FacetCount> map = new HashMap<>();
        for (FacetCount fc : facetCounts) {
            if (fc != null && fc.fieldName() != null) {
                map.put(fc.fieldName(), fc);
            }
        }
        return map;
    }

    private Map<String, Long> extractValueCounts(FacetCount facetCount) {
        if (facetCount == null || facetCount.counts() == null) {
            return Map.of();
        }
        Map<String, Long> counts = new LinkedHashMap<>();
        for (FacetValueCount item : facetCount.counts()) {
            if (item != null && item.value() != null) {
                counts.put(item.value(), item.count());
            }
        }
        return counts;
    }
}
