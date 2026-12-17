package com.zyntro.api.search.service;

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
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.dto.SearchResponseDto;
import com.zyntro.api.search.dto.SearchSuggestResponseDto;
import com.zyntro.api.search.typesense.TypesenseClient;
import com.zyntro.api.search.typesense.TypesenseException;
import com.zyntro.api.search.typesense.TypesenseModels.FacetCount;
import com.zyntro.api.search.typesense.TypesenseModels.FacetStats;
import com.zyntro.api.search.typesense.TypesenseModels.FacetValueCount;
import com.zyntro.api.search.typesense.TypesenseModels.Hit;
import com.zyntro.api.search.typesense.TypesenseModels.MultiSearchResponse;
import com.zyntro.api.search.typesense.TypesenseModels.SearchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SearchQueryServiceTest {

    private TypesenseClient typesenseClient;
    private MongoTemplate mongoTemplate;
    private CategoryRepository categoryRepository;
    private BrandRepository brandRepository;
    private SpecTemplateRepository specTemplateRepository;
    private SearchQueryService queryService;

    private CategoryDocument phones;
    private BrandDocument apple;
    private BrandDocument samsung;
    private SpecTemplateDocument phoneTmpl;
    private ProductDocument iphoneDoc;
    private ProductDocument galaxyDoc;

    @BeforeEach
    void setUp() {
        typesenseClient = mock(TypesenseClient.class);
        mongoTemplate = mock(MongoTemplate.class);
        categoryRepository = mock(CategoryRepository.class);
        brandRepository = mock(BrandRepository.class);
        specTemplateRepository = mock(SpecTemplateRepository.class);
        MediaStorageService mediaStorage = mock(MediaStorageService.class);

        ProductIndexMapper mapper = new ProductIndexMapper(mediaStorage);
        SearchCriteriaSupport criteriaSupport = new SearchCriteriaSupport(
                categoryRepository, brandRepository, specTemplateRepository, mapper
        );
        MongoFallbackSearchService fallbackService = new MongoFallbackSearchService(
                mongoTemplate, categoryRepository, brandRepository, mapper, criteriaSupport
        );
        SearchProperties props = new SearchProperties(
                true, "http://localhost:8108", "dev_key", "zyntro_products", 1000, 2000, true, null
        );
        queryService = new SearchQueryService(
                props, typesenseClient, criteriaSupport, mapper, fallbackService, categoryRepository, brandRepository
        );

        phones = CategoryDocument.builder()
                .id("c-phones").slug("phones").nameEn("Smartphones").nameAr("الهواتف الذكية")
                .level(1).ancestors(List.of()).specTemplateId("t-phone").productCount(2).active(true).build();
        apple = BrandDocument.builder()
                .id("b-apple").slug("apple").nameEn("Apple").nameAr("أبل").productCount(1).active(true).sortOrder(1).build();
        samsung = BrandDocument.builder()
                .id("b-samsung").slug("samsung").nameEn("Samsung").nameAr("سامسونج").productCount(1).active(true).sortOrder(2).build();
        phoneTmpl = SpecTemplateDocument.builder()
                .id("t-phone").slug("smartphone-specs").nameEn("Smartphone specifications").nameAr("مواصفات الهواتف").active(true)
                .fields(List.of(
                        SpecFieldDefinition.builder()
                                .key("ram_gb").labelEn("RAM memory").labelAr("الذاكرة العشوائية")
                                .groupEn("Performance").groupAr("الأداء").dataType(SpecFieldType.NUMBER)
                                .unitEn("GB").unitAr("جيجابايت").filterable(true).sortOrder(1)
                                .minValue(BigDecimal.valueOf(4)).maxValue(BigDecimal.valueOf(24)).build(),
                        SpecFieldDefinition.builder()
                                .key("display_type").labelEn("Panel type").labelAr("نوع الشاشة")
                                .groupEn("Display").groupAr("الشاشة").dataType(SpecFieldType.ENUM)
                                .filterable(true).sortOrder(2)
                                .allowedValues(List.of(
                                        SpecOption.builder().value("OLED").labelEn("OLED").labelAr("OLED").build(),
                                        SpecOption.builder().value("LTPO_OLED").labelEn("LTPO OLED").labelAr("LTPO OLED").build()
                                )).build(),
                        SpecFieldDefinition.builder()
                                .key("network_5g").labelEn("5G support").labelAr("دعم 5G")
                                .groupEn("Connectivity").groupAr("الاتصال").dataType(SpecFieldType.BOOLEAN)
                                .filterable(true).sortOrder(3).build()
                ))
                .build();

        iphoneDoc = ProductDocument.builder()
                .id("p-iphone").slug("iphone-16-pro").categoryId("c-phones").categoryPathIds(List.of("c-phones"))
                .brandId("b-apple").modelNumber("A3293")
                .nameEn("Apple iPhone 16 Pro").nameAr("أبل آيفون 16 برو")
                .status(ProductStatus.PUBLISHED).featured(true).inStock(true).hasDiscount(false)
                .variants(List.of(ProductVariant.builder().id("v1").sku("IPH16P").price(new BigDecimal("56999.00")).stockQuantity(5).active(true).defaultVariant(true).build()))
                .minPrice(new BigDecimal("56999.00")).maxPrice(new BigDecimal("56999.00"))
                .specs(Map.of("ram_gb", 8, "display_type", "LTPO_OLED", "network_5g", true))
                .ratingSummary(RatingSummary.builder().averageRating(new BigDecimal("4.90")).reviewCount(10).build())
                .createdAt(Instant.parse("2026-02-01T00:00:00Z"))
                .build();

        galaxyDoc = ProductDocument.builder()
                .id("p-galaxy").slug("samsung-galaxy-s26-ultra").categoryId("c-phones").categoryPathIds(List.of("c-phones"))
                .brandId("b-samsung").modelNumber("SM-S948B")
                .nameEn("Samsung Galaxy S26 Ultra").nameAr("سامسونج جالاكسي S26 الترا")
                .status(ProductStatus.PUBLISHED).featured(false).inStock(true).hasDiscount(true)
                .variants(List.of(ProductVariant.builder().id("v2").sku("S26U").price(new BigDecimal("62999.00"))
                        .compareAtPrice(new BigDecimal("69999.00")).stockQuantity(3).active(true).defaultVariant(true).build()))
                .minPrice(new BigDecimal("62999.00")).maxPrice(new BigDecimal("62999.00"))
                .specs(Map.of("ram_gb", 12, "display_type", "OLED", "network_5g", true))
                .ratingSummary(RatingSummary.builder().averageRating(new BigDecimal("4.70")).reviewCount(5).build())
                .createdAt(Instant.parse("2026-02-05T00:00:00Z"))
                .build();

        when(categoryRepository.findAll()).thenReturn(List.of(phones));
        when(brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc()).thenReturn(List.of(apple, samsung));
        when(specTemplateRepository.findAll()).thenReturn(List.of(phoneTmpl));
    }

    @SuppressWarnings("unchecked")
    @Test
    void buildsTypesenseDisjunctiveMultiSearchWithNumericTypoProtectionAndStarQueryWhenBlank() {
        ProductIndexMapper mapper = new ProductIndexMapper(mock(MediaStorageService.class));
        Map<String, Object> iphoneTs = mapper.toTypesenseDocument(iphoneDoc, apple, phones, Map.of("c-phones", phones), phoneTmpl);

        SearchResult mainRes = new SearchResult(
                1, 1, 4,
                List.of(new Hit(iphoneTs, 100L)),
                List.of(
                        new FacetCount("inStock", List.of(new FacetValueCount("true", 1)), null),
                        new FacetCount("hasDiscount", List.of(new FacetValueCount("false", 1)), null),
                        new FacetCount("spec_num_ram_gb", List.of(new FacetValueCount("8", 1)), new FacetStats(8.0, 12.0, 2L)),
                        new FacetCount("spec_bool_network_5g", List.of(new FacetValueCount("true", 1)), null)
                ),
                null, null
        );
        SearchResult catDisj = new SearchResult(1, 1, 2, List.of(), List.of(
                new FacetCount("categoryPathSlugs", List.of(new FacetValueCount("phones", 1)), null)
        ), null, null);
        SearchResult brandDisj = new SearchResult(2, 1, 2, List.of(), List.of(
                new FacetCount("brandSlug", List.of(new FacetValueCount("apple", 1), new FacetValueCount("samsung", 1)), null)
        ), null, null);
        SearchResult priceDisj = new SearchResult(1, 1, 2, List.of(), List.of(
                new FacetCount("minPrice", List.of(), new FacetStats(56999.0, 56999.0, 1L)),
                new FacetCount("maxPrice", List.of(), new FacetStats(62999.0, 62999.0, 1L))
        ), null, null);
        SearchResult displayDisj = new SearchResult(2, 1, 2, List.of(), List.of(
                new FacetCount("spec_enum_display_type", List.of(
                        new FacetValueCount("LTPO_OLED", 1),
                        new FacetValueCount("OLED", 1)
                ), null)
        ), null, null);

        when(typesenseClient.multiSearch(anyList())).thenReturn(
                new MultiSearchResponse(List.of(mainRes, catDisj, brandDisj, priceDisj, displayDisj))
        );

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("brand", "apple");
        params.add("spec.display_type", "LTPO_OLED");

        SearchResponseDto resp = queryService.search(
                "iphone 16", "phones", new BigDecimal("40000"), new BigDecimal("70000"),
                true, null, null, null, "en", 0, 12, params
        );

        assertFalse(resp.fallbackUsed());
        assertEquals(1, resp.items().size());
        assertEquals("iphone-16-pro", resp.items().get(0).slug());
        assertEquals("relevance", resp.sort());
        assertEquals(new BigDecimal("56999"), resp.facets().priceRange().min());
        assertEquals(new BigDecimal("62999"), resp.facets().priceRange().max());
        // Disjunctive brand count retains samsung=1 even while brand=apple is selected
        assertEquals(2, resp.facets().brands().size());
        // Disjunctive spec count retains OLED=1 while LTPO_OLED is selected
        assertEquals(1L, resp.facets().specs().get(1).options().get(0).count());

        ArgumentCaptor<List<Map<String, Object>>> searchesCap = ArgumentCaptor.forClass(List.class);
        verify(typesenseClient).multiSearch(searchesCap.capture());
        List<Map<String, Object>> sent = searchesCap.getValue();
        assertEquals(5, sent.size());
        Map<String, Object> mainReq = sent.get(0);
        assertEquals(false, mainReq.get("enable_typos_for_numerical_tokens"));
        assertEquals(4, mainReq.get("min_len_1typo"));
        assertEquals(7, mainReq.get("min_len_2typo"));
        String filterBy = String.valueOf(mainReq.get("filter_by"));
        assertTrue(filterBy.contains("maxPrice:>=40000"));
        assertTrue(filterBy.contains("minPrice:<=70000"));
        assertTrue(filterBy.contains("spec_enum_display_type:=[`LTPO_OLED`]"));

        // Blank query sends q="*" and never sorts by _text_match
        when(typesenseClient.multiSearch(anyList())).thenReturn(new MultiSearchResponse(List.of(
                new SearchResult(1, 1, 1, List.of(), List.of(), null, null)
        )));
        queryService.search("   ", null, null, null, null, null, null, "relevance", "en", 0, 12, null);
        verify(typesenseClient, org.mockito.Mockito.times(2)).multiSearch(searchesCap.capture());
        Map<String, Object> blankReq = searchesCap.getValue().get(0);
        assertEquals("*", blankReq.get("q"));
        assertFalse(String.valueOf(blankReq.get("sort_by")).contains("_text_match"));
    }

    @Test
    void fallsBackGracefullyToMongoDbOnTypesenseFailureForBothSearchAndSuggest() {
        when(typesenseClient.multiSearch(anyList())).thenThrow(new TypesenseException("Connection refused"));
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of(iphoneDoc, galaxyDoc));

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("specMin.ram_gb", "10");

        SearchResponseDto fallbackSearch = queryService.search(
                "جالاكسي", "phones", null, null, true, true, new BigDecimal("4.5"),
                "price_asc", "ar", 0, 12, params
        );
        assertTrue(fallbackSearch.fallbackUsed());
        assertEquals(1, fallbackSearch.items().size());
        assertEquals("samsung-galaxy-s26-ultra", fallbackSearch.items().get(0).slug());
        assertEquals("سامسونج جالاكسي S26 الترا", fallbackSearch.items().get(0).name());
        assertNotNull(fallbackSearch.facets().specs());

        SearchSuggestResponseDto fallbackSuggest = queryService.suggest("ايفون ١٦", "en", 6);
        assertTrue(fallbackSuggest.fallbackUsed());
        assertEquals(1, fallbackSuggest.products().size());
        assertEquals("iphone-16-pro", fallbackSuggest.products().get(0).slug());
    }
}
