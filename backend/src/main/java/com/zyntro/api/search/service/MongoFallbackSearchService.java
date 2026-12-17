package com.zyntro.api.search.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.dto.ProductCardDto;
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
import com.zyntro.api.search.util.SearchSynonyms;
import com.zyntro.api.search.util.SearchTextNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** MongoDB-backed search and suggestion fallback used whenever Typesense is disabled, unhealthy, or fails. */
@Slf4j
@Service
@RequiredArgsConstructor
public class MongoFallbackSearchService {

    static final int MAX_FALLBACK_SCAN_LIMIT = 2000;

    private final MongoTemplate mongoTemplate;
    private final ProductIndexMapper productIndexMapper;
    private final SearchCriteriaSupport criteriaSupport;

    public SearchResponseDto search(ParsedSearchRequest req, long startNanos) {
        if (req.unknownOrInactiveCategory() || req.activeBrandsById().isEmpty()) {
            return emptyResponse(req, startNanos);
        }

        Set<String> activeCategoryIds = req.allCategories().stream()
                .filter(cat -> productIndexMapper.isCategoryHierarchyActive(cat, req.allCategoriesById()))
                .map(CategoryDocument::getId)
                .collect(Collectors.toSet());
        if (activeCategoryIds.isEmpty()) {
            return emptyResponse(req, startNanos);
        }

        List<ProductDocument> visibleProducts = loadVisibleProducts(
                activeCategoryIds, req.activeBrandsById().keySet(), req, false
        );
        List<String> queryTokens = tokenizeWithSynonyms(req.normalizedQuery());

        List<ScoredProduct> queryMatched = new ArrayList<>();
        for (ProductDocument doc : visibleProducts) {
            int score = queryTokens.isEmpty()
                    ? 1
                    : computeQueryMatchScore(doc, queryTokens, req.allCategoriesById(), req.activeBrandsById());
            if (score > 0) {
                queryMatched.add(new ScoredProduct(doc, score));
            }
        }

        List<ScoredProduct> fullMatches = queryMatched.stream()
                .filter(sp -> matchesAllFilters(sp.doc(), req, null))
                .sorted(buildComparator(req.sort()))
                .toList();

        long totalItems = fullMatches.size();
        int totalPages = req.size() == 0 ? 0 : (int) Math.ceil((double) totalItems / req.size());
        int fromIndex = Math.min(req.page() * req.size(), fullMatches.size());
        int toIndex = Math.min(fromIndex + req.size(), fullMatches.size());
        List<ProductCardDto> items = fullMatches.subList(fromIndex, toIndex).stream()
                .map(sp -> productIndexMapper.toCardDto(
                        sp.doc(), req.arabic(), req.allCategoriesById(), req.activeBrandsById()
                ))
                .toList();

        SearchFacetsDto facets = buildDisjunctiveFacets(req, queryMatched, fullMatches);
        long elapsedMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);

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
                elapsedMs,
                true,
                req.categoryContext(),
                facets
        );
    }

    public SearchSuggestResponseDto suggest(
            String displayQuery,
            String normalizedQuery,
            boolean arabic,
            int limit
    ) {
        TaxonomySnapshot taxonomy = criteriaSupport.loadTaxonomySnapshot();
        List<CategoryDocument> allCategories = taxonomy.allCategories();
        Map<String, CategoryDocument> categoriesById = taxonomy.allCategoriesById();
        List<BrandDocument> activeBrands = taxonomy.activeBrands();
        Map<String, BrandDocument> activeBrandsById = taxonomy.activeBrandsById();

        Set<String> activeCategoryIds = allCategories.stream()
                .filter(cat -> productIndexMapper.isCategoryHierarchyActive(cat, categoriesById))
                .map(CategoryDocument::getId)
                .collect(Collectors.toSet());

        if (activeCategoryIds.isEmpty() || activeBrandsById.isEmpty() || normalizedQuery.isEmpty()) {
            return new SearchSuggestResponseDto(displayQuery, List.of(), List.of(), List.of(), true);
        }

        List<ProductDocument> visible = loadVisibleProducts(activeCategoryIds, activeBrandsById.keySet(), null, true);
        List<String> queryTokens = tokenizeWithSynonyms(normalizedQuery);

        List<ScoredProduct> scored = new ArrayList<>();
        for (ProductDocument doc : visible) {
            int score = computeQueryMatchScore(doc, queryTokens, categoriesById, activeBrandsById);
            if (score > 0) {
                scored.add(new ScoredProduct(doc, score));
            }
        }
        scored.sort(buildComparator("relevance"));

        List<ProductSuggestDto> productSuggests = scored.stream()
                .limit(limit)
                .map(sp -> productIndexMapper.toSuggestDto(sp.doc(), arabic, categoriesById, activeBrandsById))
                .toList();

        Map<String, Long> categoryMatchCounts = new LinkedHashMap<>();
        Map<String, Long> brandMatchCounts = new LinkedHashMap<>();
        for (ScoredProduct sp : scored) {
            ProductDocument doc = sp.doc();
            if (doc.getCategoryPathIds() != null) {
                for (String catId : doc.getCategoryPathIds()) {
                    CategoryDocument cat = categoriesById.get(catId);
                    if (cat != null) {
                        categoryMatchCounts.merge(cat.getSlug(), 1L, Long::sum);
                    }
                }
            }
            BrandDocument brand = activeBrandsById.get(doc.getBrandId());
            if (brand != null) {
                brandMatchCounts.merge(brand.getSlug(), 1L, Long::sum);
            }
        }

        int maxTaxonomySuggests = Math.min(limit, 5);
        List<SimpleSuggestRefDto> categorySuggests = buildCategorySuggests(
                normalizedQuery, arabic, allCategories, categoriesById, categoryMatchCounts, maxTaxonomySuggests
        );
        List<SimpleSuggestRefDto> brandSuggests = buildBrandSuggests(
                normalizedQuery, arabic, activeBrands, brandMatchCounts, maxTaxonomySuggests
        );

        return new SearchSuggestResponseDto(displayQuery, productSuggests, categorySuggests, brandSuggests, true);
    }

    public List<SimpleSuggestRefDto> buildCategorySuggests(
            String normalizedQuery,
            boolean arabic,
            List<CategoryDocument> allCategories,
            Map<String, CategoryDocument> categoriesById,
            Map<String, Long> facetCountsBySlug,
            int maxItems
    ) {
        List<SimpleSuggestRefDto> directMatches = new ArrayList<>();
        Set<String> seenSlugs = new LinkedHashSet<>();
        List<String> queryVariants = tokenizeWithSynonyms(normalizedQuery);

        allCategories.stream()
                .filter(cat -> productIndexMapper.isCategoryHierarchyActive(cat, categoriesById))
                .filter(cat -> matchesTaxonomyQuery(queryVariants, cat.getSlug(), cat.getNameEn(), cat.getNameAr()))
                .sorted(Comparator.comparingInt(CategoryDocument::getLevel).thenComparingInt(CategoryDocument::getSortOrder))
                .forEach(cat -> {
                    if (seenSlugs.size() < maxItems && seenSlugs.add(cat.getSlug())) {
                        String name = SearchTextNormalizer.toPlainText(
                                arabic
                                        ? CatalogValidationSupport.fallbackText(cat.getNameAr(), cat.getNameEn())
                                        : cat.getNameEn()
                        );
                        directMatches.add(new SimpleSuggestRefDto(cat.getSlug(), name, cat.getProductCount()));
                    }
                });

        if (directMatches.size() < maxItems && facetCountsBySlug != null && !facetCountsBySlug.isEmpty()) {
            Map<String, CategoryDocument> activeBySlug = allCategories.stream()
                    .filter(cat -> productIndexMapper.isCategoryHierarchyActive(cat, categoriesById))
                    .collect(Collectors.toMap(CategoryDocument::getSlug, c -> c, (a, b) -> a));

            facetCountsBySlug.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .forEach(e -> {
                        if (directMatches.size() < maxItems && !seenSlugs.contains(e.getKey())) {
                            CategoryDocument cat = activeBySlug.get(e.getKey());
                            if (cat != null) {
                                seenSlugs.add(cat.getSlug());
                                String name = SearchTextNormalizer.toPlainText(
                                        arabic
                                                ? CatalogValidationSupport.fallbackText(cat.getNameAr(), cat.getNameEn())
                                                : cat.getNameEn()
                                );
                                directMatches.add(new SimpleSuggestRefDto(cat.getSlug(), name, cat.getProductCount()));
                            }
                        }
                    });
        }
        return directMatches;
    }

    public List<SimpleSuggestRefDto> buildBrandSuggests(
            String normalizedQuery,
            boolean arabic,
            List<BrandDocument> activeBrands,
            Map<String, Long> facetCountsBySlug,
            int maxItems
    ) {
        List<SimpleSuggestRefDto> directMatches = new ArrayList<>();
        Set<String> seenSlugs = new LinkedHashSet<>();
        List<String> queryVariants = tokenizeWithSynonyms(normalizedQuery);

        activeBrands.stream()
                .filter(brand -> matchesTaxonomyQuery(queryVariants, brand.getSlug(), brand.getNameEn(), brand.getNameAr()))
                .forEach(brand -> {
                    if (seenSlugs.size() < maxItems && seenSlugs.add(brand.getSlug())) {
                        String name = SearchTextNormalizer.toPlainText(
                                arabic
                                        ? CatalogValidationSupport.fallbackText(brand.getNameAr(), brand.getNameEn())
                                        : brand.getNameEn()
                        );
                        directMatches.add(new SimpleSuggestRefDto(brand.getSlug(), name, brand.getProductCount()));
                    }
                });

        if (directMatches.size() < maxItems && facetCountsBySlug != null && !facetCountsBySlug.isEmpty()) {
            Map<String, BrandDocument> activeBySlug = activeBrands.stream()
                    .collect(Collectors.toMap(BrandDocument::getSlug, b -> b, (a, b) -> a));
            facetCountsBySlug.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .forEach(e -> {
                        if (directMatches.size() < maxItems && !seenSlugs.contains(e.getKey())) {
                            BrandDocument brand = activeBySlug.get(e.getKey());
                            if (brand != null) {
                                seenSlugs.add(brand.getSlug());
                                String name = SearchTextNormalizer.toPlainText(
                                        arabic
                                                ? CatalogValidationSupport.fallbackText(brand.getNameAr(), brand.getNameEn())
                                                : brand.getNameEn()
                                );
                                directMatches.add(new SimpleSuggestRefDto(brand.getSlug(), name, brand.getProductCount()));
                            }
                        }
                    });
        }
        return directMatches;
    }

    private List<ProductDocument> loadVisibleProducts(
            Set<String> activeCategoryIds,
            Set<String> activeBrandIds,
            ParsedSearchRequest req,
            boolean forSuggest
    ) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("status").is(ProductStatus.PUBLISHED));
        filters.add(Criteria.where("categoryId").in(activeCategoryIds));
        filters.add(Criteria.where("brandId").in(activeBrandIds));
        if (req != null) {
            if (req.inStock()) {
                filters.add(Criteria.where("inStock").is(true));
            }
            if (req.discounted()) {
                filters.add(Criteria.where("hasDiscount").is(true));
            }
            if (req.minRating() != null) {
                filters.add(Criteria.where("ratingSummary.averageRating").gte(req.minRating()));
            }
        }
        Query query = new Query(new Criteria().andOperator(filters.toArray(Criteria[]::new)));
        query.fields()
                .exclude("previousSlugs")
                .exclude("specTemplateVersion")
                .exclude("updatedAt");
        if (forSuggest) {
            query.fields()
                    .exclude("descriptionEn")
                    .exclude("descriptionAr")
                    .exclude("warranty");
        }
        query.limit(MAX_FALLBACK_SCAN_LIMIT);
        List<ProductDocument> results = mongoTemplate.find(query, ProductDocument.class);
        if (results.size() >= MAX_FALLBACK_SCAN_LIMIT) {
            log.warn("MongoDB fallback search reached scan limit of {} visible products.", MAX_FALLBACK_SCAN_LIMIT);
        }
        return results;
    }

    private SearchFacetsDto buildDisjunctiveFacets(
            ParsedSearchRequest req,
            List<ScoredProduct> queryMatched,
            List<ScoredProduct> fullMatches
    ) {
        // Categories (omitting category filter)
        Map<String, Long> categorySlugCounts = new HashMap<>();
        List<ScoredProduct> catSlice = req.resolvedCategory() == null
                ? fullMatches
                : queryMatched.stream().filter(sp -> matchesAllFilters(sp.doc(), req, "category")).toList();
        for (ScoredProduct sp : catSlice) {
            if (sp.doc().getCategoryPathIds() != null) {
                for (String catId : sp.doc().getCategoryPathIds()) {
                    CategoryDocument cat = req.allCategoriesById().get(catId);
                    if (cat != null) {
                        categorySlugCounts.merge(cat.getSlug(), 1L, Long::sum);
                    }
                }
            }
        }
        List<FacetOptionDto> categoryFacets = criteriaSupport.buildCategoryFacets(
                req.allCategories(),
                req.allCategoriesById(),
                categorySlugCounts,
                req.resolvedCategory() == null ? null : req.resolvedCategory().getSlug(),
                req.arabic()
        );

        // Brands (omitting brand filter)
        Map<String, Long> brandSlugCounts = new HashMap<>();
        List<ScoredProduct> brandSlice = req.brandSlugs().isEmpty()
                ? fullMatches
                : queryMatched.stream().filter(sp -> matchesAllFilters(sp.doc(), req, "brand")).toList();
        for (ScoredProduct sp : brandSlice) {
            BrandDocument brand = req.activeBrandsById().get(sp.doc().getBrandId());
            if (brand != null) {
                brandSlugCounts.merge(brand.getSlug(), 1L, Long::sum);
            }
        }
        List<FacetOptionDto> brandFacets = criteriaSupport.buildBrandFacets(
                req.activeBrands(), brandSlugCounts, req.brandSlugs(), req.arabic()
        );

        // Price range (omitting price filter)
        List<ScoredProduct> priceSlice = (req.minPrice() == null && req.maxPrice() == null)
                ? fullMatches
                : queryMatched.stream().filter(sp -> matchesAllFilters(sp.doc(), req, "price")).toList();
        BigDecimal minBound = null;
        BigDecimal maxBound = null;
        for (ScoredProduct sp : priceSlice) {
            BigDecimal pMin = sp.doc().getMinPrice();
            BigDecimal pMax = sp.doc().getMaxPrice() != null ? sp.doc().getMaxPrice() : pMin;
            if (pMin != null && (minBound == null || pMin.compareTo(minBound) < 0)) {
                minBound = pMin;
            }
            if (pMax != null && (maxBound == null || pMax.compareTo(maxBound) > 0)) {
                maxBound = pMax;
            }
        }
        PriceRangeFacetDto priceRange = new PriceRangeFacetDto(minBound, maxBound, req.minPrice(), req.maxPrice());

        long inStockCount = fullMatches.stream().filter(sp -> sp.doc().isInStock()).count();
        long discountedCount = fullMatches.stream().filter(sp -> sp.doc().isHasDiscount()).count();

        // Spec facets (disjunctive per active spec key)
        Map<String, Map<String, Long>> optionCountsByKey = new HashMap<>();
        Map<String, NumericStats> numericStatsByKey = new HashMap<>();
        Map<String, ValidatedSpecFilter> activeByKey = req.specFiltersByKey();

        for (SpecFieldDefinition field : req.filterableSpecFields()) {
            String key = field.getKey();
            List<ScoredProduct> slice = activeByKey.containsKey(key)
                    ? queryMatched.stream().filter(sp -> matchesAllFilters(sp.doc(), req, "spec:" + key)).toList()
                    : fullMatches;

            Map<String, Long> counts = new HashMap<>();
            BigDecimal minNum = null;
            BigDecimal maxNum = null;
            for (ScoredProduct sp : slice) {
                Map<String, Object> specs = sp.doc().getSpecs();
                if (specs == null) {
                    continue;
                }
                Object val = specs.get(key);
                if (val == null) {
                    continue;
                }
                switch (field.getDataType()) {
                    case ENUM -> counts.merge(String.valueOf(val).trim(), 1L, Long::sum);
                    case MULTI_ENUM -> {
                        if (val instanceof Collection<?> coll) {
                            for (Object item : coll) {
                                if (item != null) {
                                    counts.merge(String.valueOf(item).trim(), 1L, Long::sum);
                                }
                            }
                        }
                    }
                    case BOOLEAN -> counts.merge(Boolean.TRUE.equals(val) ? "true" : "false", 1L, Long::sum);
                    case NUMBER -> {
                        BigDecimal bd = toBigDecimal(val);
                        if (bd != null) {
                            counts.merge(SearchCriteriaSupport.formatBigDecimal(bd), 1L, Long::sum);
                            if (minNum == null || bd.compareTo(minNum) < 0) {
                                minNum = bd;
                            }
                            if (maxNum == null || bd.compareTo(maxNum) > 0) {
                                maxNum = bd;
                            }
                        }
                    }
                    case TEXT -> { }
                }
            }
            optionCountsByKey.put(key, counts);
            if (field.getDataType() == SpecFieldType.NUMBER && minNum != null && maxNum != null) {
                numericStatsByKey.put(key, new NumericStats(minNum, maxNum));
            }
        }

        List<SpecFacetDto> specFacets = criteriaSupport.buildSpecFacets(
                req.filterableSpecFields(), req.specFilters(), optionCountsByKey, numericStatsByKey, req.arabic()
        );

        return new SearchFacetsDto(categoryFacets, brandFacets, priceRange, inStockCount, discountedCount, specFacets);
    }

    private boolean matchesAllFilters(ProductDocument doc, ParsedSearchRequest req, String omittedDimension) {
        if (!"category".equals(omittedDimension) && req.resolvedCategory() != null) {
            if (doc.getCategoryPathIds() == null || !doc.getCategoryPathIds().contains(req.resolvedCategory().getId())) {
                return false;
            }
        }
        if (!"brand".equals(omittedDimension) && !req.brandSlugs().isEmpty()) {
            BrandDocument brand = req.activeBrandsById().get(doc.getBrandId());
            if (brand == null || !req.brandSlugs().contains(brand.getSlug())) {
                return false;
            }
        }
        if (!"price".equals(omittedDimension)) {
            if (req.minPrice() != null && req.maxPrice() != null && req.minPrice().compareTo(req.maxPrice()) > 0) {
                return false;
            }
            BigDecimal docMin = doc.getMinPrice() != null ? doc.getMinPrice() : BigDecimal.ZERO;
            BigDecimal docMax = doc.getMaxPrice() != null ? doc.getMaxPrice() : docMin;
            if (req.minPrice() != null && docMax.compareTo(req.minPrice()) < 0) {
                return false;
            }
            if (req.maxPrice() != null && docMin.compareTo(req.maxPrice()) > 0) {
                return false;
            }
        }
        if (req.inStock() && !doc.isInStock()) {
            return false;
        }
        if (req.discounted() && !doc.isHasDiscount()) {
            return false;
        }
        if (req.minRating() != null) {
            BigDecimal avg = doc.getRatingSummary() == null || doc.getRatingSummary().getAverageRating() == null
                    ? BigDecimal.ZERO
                    : doc.getRatingSummary().getAverageRating();
            if (avg.compareTo(req.minRating()) < 0) {
                return false;
            }
        }
        for (ValidatedSpecFilter spec : req.specFilters()) {
            if (("spec:" + spec.key()).equals(omittedDimension)) {
                continue;
            }
            if (!matchesSpecFilter(doc, spec)) {
                return false;
            }
        }
        return true;
    }

    private boolean matchesSpecFilter(ProductDocument doc, ValidatedSpecFilter spec) {
        if (spec.impossibleRange()) {
            return false;
        }
        Map<String, Object> specs = doc.getSpecs();
        if (specs == null) {
            return false;
        }
        Object raw = specs.get(spec.key());
        if (raw == null) {
            return false;
        }
        return switch (spec.field().getDataType()) {
            case ENUM -> spec.selectedValues().contains(String.valueOf(raw).trim());
            case MULTI_ENUM -> {
                if (!(raw instanceof Collection<?> coll)) {
                    yield false;
                }
                Set<String> selected = Set.copyOf(spec.selectedValues());
                yield coll.stream().filter(Objects::nonNull).map(o -> String.valueOf(o).trim()).anyMatch(selected::contains);
            }
            case BOOLEAN -> {
                String str = Boolean.TRUE.equals(raw) ? "true" : "false";
                yield spec.selectedValues().contains(str);
            }
            case NUMBER -> {
                BigDecimal val = toBigDecimal(raw);
                if (val == null) {
                    yield false;
                }
                if (spec.min() != null && val.compareTo(spec.min()) < 0) {
                    yield false;
                }
                if (spec.max() != null && val.compareTo(spec.max()) > 0) {
                    yield false;
                }
                if (!spec.discreteNumbers().isEmpty()) {
                    yield spec.discreteNumbers().stream().anyMatch(target -> val.compareTo(target) == 0);
                }
                yield true;
            }
            case TEXT -> true;
        };
    }

    private int computeQueryMatchScore(
            ProductDocument doc,
            List<String> queryTerms,
            Map<String, CategoryDocument> categoriesById,
            Map<String, BrandDocument> brandsById
    ) {
        String nameText = SearchTextNormalizer.normalizeDocumentText(
                safe(doc.getNameEn()) + " " + safe(doc.getNameAr())
        );
        String modelAndSkus = SearchTextNormalizer.normalizeDocumentText(
                safe(doc.getModelNumber()) + " " + collectVariantText(doc)
        );
        BrandDocument brand = brandsById.get(doc.getBrandId());
        String brandText = brand == null ? "" : SearchTextNormalizer.normalizeDocumentText(
                safe(brand.getNameEn()) + " " + safe(brand.getNameAr())
        );
        CategoryDocument cat = categoriesById.get(doc.getCategoryId());
        String catText = cat == null ? "" : SearchTextNormalizer.normalizeDocumentText(
                safe(cat.getNameEn()) + " " + safe(cat.getNameAr())
        );
        String bodyText = SearchTextNormalizer.normalizeDocumentText(
                safe(doc.getShortDescriptionEn()) + " " + safe(doc.getShortDescriptionAr())
                        + " " + collectKeyFeaturesText(doc)
        );

        int bestScore = 0;
        for (String term : queryTerms) {
            String[] words = term.split("\\s+");
            int termScore = 0;
            boolean allWordsMatched = true;
            for (String w : words) {
                if (w.isEmpty()) {
                    continue;
                }
                int wScore = 0;
                if (nameText.contains(w)) {
                    wScore += nameText.startsWith(w) ? 30 : 20;
                }
                if (modelAndSkus.contains(w)) {
                    wScore += 18;
                }
                if (brandText.contains(w)) {
                    wScore += 12;
                }
                if (catText.contains(w)) {
                    wScore += 8;
                }
                if (bodyText.contains(w)) {
                    wScore += 4;
                }
                if (wScore == 0) {
                    allWordsMatched = false;
                    break;
                }
                termScore += wScore;
            }
            if (allWordsMatched && termScore > bestScore) {
                bestScore = termScore;
            }
        }
        return bestScore;
    }

    private List<String> tokenizeWithSynonyms(String normalizedQuery) {
        if (normalizedQuery == null || normalizedQuery.isBlank()) {
            return List.of();
        }
        Set<String> expansions = new LinkedHashSet<>();
        expansions.add(normalizedQuery);
        for (SearchSynonyms.SynonymEntry entry : SearchSynonyms.all()) {
            for (String syn : entry.synonyms()) {
                if (normalizedQuery.equals(syn) || normalizedQuery.contains(syn)) {
                    for (String peer : entry.synonyms()) {
                        expansions.add(normalizedQuery.replace(syn, peer));
                    }
                }
            }
        }
        return List.copyOf(expansions);
    }

    private boolean matchesTaxonomyQuery(List<String> queryVariants, String slug, String nameEn, String nameAr) {
        String normNameEn = SearchTextNormalizer.normalizeDocumentText(nameEn);
        String normNameAr = SearchTextNormalizer.normalizeDocumentText(nameAr);
        String normSlug = SearchTextNormalizer.normalizeDocumentText(slug == null ? "" : slug.replace('-', ' '));
        for (String variant : queryVariants) {
            if (normNameEn.contains(variant) || normNameAr.contains(variant) || normSlug.contains(variant)) {
                return true;
            }
        }
        return false;
    }

    private Comparator<ScoredProduct> buildComparator(String sort) {
        return switch (sort) {
            case "relevance" -> Comparator
                    .comparingInt(ScoredProduct::score).reversed()
                    .thenComparing(sp -> sp.doc().isFeatured(), Comparator.reverseOrder())
                    .thenComparing(sp -> safeCreatedAt(sp.doc()), Comparator.reverseOrder());
            case "newest" -> Comparator
                    .comparing((ScoredProduct sp) -> safeCreatedAt(sp.doc()), Comparator.reverseOrder());
            case "price_asc" -> Comparator
                    .comparing((ScoredProduct sp) -> safePrice(sp.doc()))
                    .thenComparing(sp -> sp.doc().isFeatured(), Comparator.reverseOrder());
            case "price_desc" -> Comparator
                    .comparing((ScoredProduct sp) -> safePrice(sp.doc()), Comparator.reverseOrder())
                    .thenComparing(sp -> sp.doc().isFeatured(), Comparator.reverseOrder());
            case "rating_desc" -> Comparator
                    .comparing((ScoredProduct sp) -> safeRating(sp.doc()), Comparator.reverseOrder())
                    .thenComparing(sp -> safeReviewCount(sp.doc()), Comparator.reverseOrder());
            default -> Comparator
                    .comparing((ScoredProduct sp) -> sp.doc().isFeatured(), Comparator.reverseOrder())
                    .thenComparing(sp -> safeCreatedAt(sp.doc()), Comparator.reverseOrder());
        };
    }

    private SearchResponseDto emptyResponse(ParsedSearchRequest req, long startNanos) {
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
                true,
                req.categoryContext(),
                SearchFacetsDto.empty(new PriceRangeFacetDto(null, null, req.minPrice(), req.maxPrice()))
        );
    }

    private String collectVariantText(ProductDocument doc) {
        if (doc.getVariants() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (ProductVariant v : doc.getVariants()) {
            if (v.getSku() != null) {
                sb.append(v.getSku()).append(' ');
            }
            if (v.getLabelEn() != null) {
                sb.append(v.getLabelEn()).append(' ');
            }
        }
        return sb.toString();
    }

    private String collectKeyFeaturesText(ProductDocument doc) {
        if (doc.getKeyFeatures() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (ProductKeyFeatureGroup g : doc.getKeyFeatures()) {
            if (g == null) {
                continue;
            }
            if (g.getTitleEn() != null) sb.append(g.getTitleEn()).append(' ');
            if (g.getTitleAr() != null) sb.append(g.getTitleAr()).append(' ');
            if (g.getBulletsEn() != null) g.getBulletsEn().forEach(b -> sb.append(b).append(' '));
            if (g.getBulletsAr() != null) g.getBulletsAr().forEach(b -> sb.append(b).append(' '));
        }
        return sb.toString();
    }

    private static BigDecimal toBigDecimal(Object val) {
        if (val instanceof BigDecimal bd) {
            return bd;
        }
        if (val instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return new BigDecimal(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Instant safeCreatedAt(ProductDocument doc) {
        return doc.getCreatedAt() == null ? Instant.EPOCH : doc.getCreatedAt();
    }

    private static BigDecimal safePrice(ProductDocument doc) {
        return doc.getMinPrice() == null ? BigDecimal.ZERO : doc.getMinPrice();
    }

    private static BigDecimal safeRating(ProductDocument doc) {
        RatingSummary r = doc.getRatingSummary();
        return r == null || r.getAverageRating() == null ? BigDecimal.ZERO : r.getAverageRating();
    }

    private static int safeReviewCount(ProductDocument doc) {
        RatingSummary r = doc.getRatingSummary();
        return r == null ? 0 : r.getReviewCount();
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private record ScoredProduct(ProductDocument doc, int score) {
    }
}
