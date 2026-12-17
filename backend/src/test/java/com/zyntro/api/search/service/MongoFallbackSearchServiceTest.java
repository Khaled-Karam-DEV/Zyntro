package com.zyntro.api.search.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.search.dto.SearchResponseDto;
import com.zyntro.api.search.dto.SearchSuggestResponseDto;
import com.zyntro.api.search.service.SearchCriteriaSupport.ParsedSearchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MongoFallbackSearchServiceTest {

    private MongoTemplate mongoTemplate;
    private CategoryRepository categoryRepository;
    private BrandRepository brandRepository;
    private SpecTemplateRepository specTemplateRepository;
    private SearchCriteriaSupport criteriaSupport;
    private MongoFallbackSearchService fallbackService;

    private ProductDocument iphone;
    private ProductDocument galaxy;

    @BeforeEach
    void setUp() {
        mongoTemplate = mock(MongoTemplate.class);
        categoryRepository = mock(CategoryRepository.class);
        brandRepository = mock(BrandRepository.class);
        specTemplateRepository = mock(SpecTemplateRepository.class);
        MediaStorageService mediaStorage = mock(MediaStorageService.class);

        Map<String, Object> inMemoryCache = new ConcurrentHashMap<>();
        CatalogCacheService cacheService = new CatalogCacheService() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
                return (T) inMemoryCache.computeIfAbsent(keySuffix, k -> loader.get());
            }

            @Override
            public void evictAll() {
                inMemoryCache.clear();
            }
        };

        ProductIndexMapper mapper = new ProductIndexMapper(mediaStorage);
        criteriaSupport = new SearchCriteriaSupport(
                categoryRepository, brandRepository, specTemplateRepository, mapper, cacheService
        );
        fallbackService = new MongoFallbackSearchService(mongoTemplate, mapper, criteriaSupport);

        CategoryDocument phones = CategoryDocument.builder()
                .id("c-phones").slug("phones").nameEn("Smartphones").nameAr("الهواتف الذكية")
                .level(1).ancestors(List.of()).specTemplateId("t-phone").productCount(2).active(true).build();
        BrandDocument apple = BrandDocument.builder()
                .id("b-apple").slug("apple").nameEn("Apple").nameAr("أبل").productCount(1).active(true).sortOrder(1).build();
        BrandDocument samsung = BrandDocument.builder()
                .id("b-samsung").slug("samsung").nameEn("Samsung").nameAr("سامسونج").productCount(1).active(true).sortOrder(2).build();
        SpecTemplateDocument phoneTmpl = SpecTemplateDocument.builder()
                .id("t-phone").slug("smartphone-specs").nameEn("Smartphone Specs").nameAr("مواصفات الهواتف").active(true)
                .fields(List.of(
                        SpecFieldDefinition.builder()
                                .key("ram_gb").labelEn("RAM").labelAr("الرام").groupEn("Perf").groupAr("الأداء")
                                .dataType(SpecFieldType.NUMBER).unitEn("GB").unitAr("جيجا").filterable(true).sortOrder(1).build(),
                        SpecFieldDefinition.builder()
                                .key("display_type").labelEn("Display").labelAr("الشاشة").groupEn("Display").groupAr("الشاشة")
                                .dataType(SpecFieldType.ENUM).filterable(true).sortOrder(2)
                                .allowedValues(List.of(
                                        SpecOption.builder().value("OLED").labelEn("OLED").labelAr("OLED").build(),
                                        SpecOption.builder().value("AMOLED").labelEn("AMOLED").labelAr("AMOLED").build()
                                )).build(),
                        SpecFieldDefinition.builder()
                                .key("network_5g").labelEn("5G").labelAr("5G").groupEn("Conn").groupAr("الاتصال")
                                .dataType(SpecFieldType.BOOLEAN).filterable(true).sortOrder(3).build()
                ))
                .build();

        iphone = ProductDocument.builder()
                .id("p-iphone").slug("iphone-16-pro").categoryId("c-phones").categoryPathIds(List.of("c-phones"))
                .brandId("b-apple").modelNumber("A3293")
                .nameEn("Apple iPhone 16 Pro").nameAr("أبل آيفون 16 برو")
                .status(ProductStatus.PUBLISHED).featured(true).inStock(true).hasDiscount(false)
                .variants(List.of(ProductVariant.builder().id("v1").sku("IPH16P").price(new BigDecimal("56999")).stockQuantity(5).active(true).defaultVariant(true).build()))
                .minPrice(new BigDecimal("56999")).maxPrice(new BigDecimal("56999"))
                .specs(Map.of("ram_gb", 8, "display_type", "OLED", "network_5g", true))
                .ratingSummary(RatingSummary.builder().averageRating(new BigDecimal("4.90")).reviewCount(10).build())
                .createdAt(Instant.parse("2026-02-01T00:00:00Z"))
                .build();

        galaxy = ProductDocument.builder()
                .id("p-galaxy").slug("samsung-galaxy-s26-ultra").categoryId("c-phones").categoryPathIds(List.of("c-phones"))
                .brandId("b-samsung").modelNumber("SM-S948B")
                .nameEn("Samsung Galaxy S26 Ultra").nameAr("سامسونج جالاكسي S26 الترا")
                .status(ProductStatus.PUBLISHED).featured(false).inStock(true).hasDiscount(true)
                .variants(List.of(ProductVariant.builder().id("v2").sku("S26U").price(new BigDecimal("62999"))
                        .compareAtPrice(new BigDecimal("69999")).stockQuantity(3).active(true).defaultVariant(true).build()))
                .minPrice(new BigDecimal("62999")).maxPrice(new BigDecimal("62999"))
                .specs(Map.of("ram_gb", 12, "display_type", "AMOLED", "network_5g", true))
                .ratingSummary(RatingSummary.builder().averageRating(new BigDecimal("4.70")).reviewCount(5).build())
                .createdAt(Instant.parse("2026-02-05T00:00:00Z"))
                .build();

        when(categoryRepository.findAll()).thenReturn(List.of(phones));
        when(brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc()).thenReturn(List.of(apple, samsung));
        when(specTemplateRepository.findAll()).thenReturn(List.of(phoneTmpl));
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of(iphone, galaxy));
    }

    @Test
    void supportsDisjunctiveFacetsSpecFiltersSortingAndCachedTaxonomySuggest() {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("brand", "samsung");
        params.add("specMin.ram_gb", "8");
        params.add("spec.network_5g", "true");

        ParsedSearchRequest req = criteriaSupport.parseSearchRequest(
                null, "phones", null, null, true, null, null, "price_desc", "en", 0, 12, params
        );
        SearchResponseDto resp = fallbackService.search(req, System.nanoTime());

        assertTrue(resp.fallbackUsed());
        assertEquals(1, resp.items().size());
        assertEquals("samsung-galaxy-s26-ultra", resp.items().get(0).slug());
        // Disjunctive brand count retains apple=1 alongside selected samsung=1
        assertEquals(2, resp.facets().brands().size());
        assertNotNull(resp.facets().specs());
        assertEquals(3, resp.facets().specs().size());

        SearchSuggestResponseDto arSuggest = fallbackService.suggest("ايفون", "ايفون", true, 5);
        assertTrue(arSuggest.fallbackUsed());
        assertEquals(1, arSuggest.products().size());
        assertEquals("iphone-16-pro", arSuggest.products().get(0).slug());

        // Second search+suggest cycle reuses cached taxonomy without extra repo queries
        SearchSuggestResponseDto secondSuggest = fallbackService.suggest("هاتف", "هاتف", true, 5);
        assertTrue(secondSuggest.categories().stream().anyMatch(c -> "phones".equals(c.slug())));

        verify(categoryRepository, times(1)).findAll();
        verify(brandRepository, times(1)).findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc();
        verify(specTemplateRepository, times(1)).findAll();
    }
}
