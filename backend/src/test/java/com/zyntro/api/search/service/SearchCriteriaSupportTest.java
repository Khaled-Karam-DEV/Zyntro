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
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.search.service.SearchCriteriaSupport.ParsedSearchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SearchCriteriaSupportTest {

    private CategoryRepository categoryRepository;
    private BrandRepository brandRepository;
    private SpecTemplateRepository specTemplateRepository;
    private SearchCriteriaSupport criteriaSupport;

    @BeforeEach
    void setUp() {
        categoryRepository = mock(CategoryRepository.class);
        brandRepository = mock(BrandRepository.class);
        specTemplateRepository = mock(SpecTemplateRepository.class);
        ProductIndexMapper mapper = new ProductIndexMapper(mock(MediaStorageService.class));
        criteriaSupport = new SearchCriteriaSupport(categoryRepository, brandRepository, specTemplateRepository, mapper);

        CategoryDocument phones = CategoryDocument.builder()
                .id("c-phones").slug("phones").previousSlugs(List.of("mobile-phones"))
                .nameEn("Smartphones").nameAr("الهواتف الذكية").level(1).ancestors(List.of())
                .specTemplateId("t-phone").active(true).build();
        CategoryDocument flagship = CategoryDocument.builder()
                .id("c-flagship").slug("flagship-phones").parentId("c-phones")
                .nameEn("Flagship phones").nameAr("هواتف رائدة").level(2).ancestors(List.of("c-phones"))
                .active(true).build();
        CategoryDocument watches = CategoryDocument.builder()
                .id("c-watches").slug("smartwatches").parentId("c-phones")
                .nameEn("Smartwatches").nameAr("ساعات ذكية").level(2).ancestors(List.of("c-phones"))
                .specTemplateId("t-watch").active(true).build();
        CategoryDocument appliances = CategoryDocument.builder()
                .id("c-appl").slug("appliances")
                .nameEn("Home appliances").nameAr("الأجهزة المنزلية").level(1).ancestors(List.of())
                .active(true).build();
        CategoryDocument fridges = CategoryDocument.builder()
                .id("c-fridge").slug("refrigerators").parentId("c-appl")
                .nameEn("Refrigerators").nameAr("ثلاجات").level(2).ancestors(List.of("c-appl"))
                .specTemplateId("t-fridge").active(true).build();

        when(categoryRepository.findAll()).thenReturn(List.of(phones, flagship, watches, appliances, fridges));
        when(brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc()).thenReturn(List.of(
                BrandDocument.builder().id("b-apple").slug("apple").nameEn("Apple").nameAr("أبل").active(true).build(),
                BrandDocument.builder().id("b-samsung").slug("samsung").nameEn("Samsung").nameAr("سامسونج").active(true).build()
        ));

        SpecTemplateDocument phoneTmpl = SpecTemplateDocument.builder()
                .id("t-phone").slug("smartphone-specs").nameEn("Smartphone specifications").nameAr("مواصفات الهواتف").active(true)
                .fields(List.of(
                        SpecFieldDefinition.builder().key("ram_gb").dataType(SpecFieldType.NUMBER).filterable(true).sortOrder(1).build(),
                        SpecFieldDefinition.builder().key("display_type").dataType(SpecFieldType.ENUM).filterable(true).sortOrder(2)
                                .allowedValues(List.of(SpecOption.builder().value("OLED").labelEn("OLED").labelAr("OLED").build()))
                                .build(),
                        SpecFieldDefinition.builder().key("chipset").dataType(SpecFieldType.TEXT).filterable(true).sortOrder(3).build(),
                        SpecFieldDefinition.builder().key("camera_mp").dataType(SpecFieldType.NUMBER).filterable(false).sortOrder(4).build()
                ))
                .build();
        SpecTemplateDocument watchTmpl = SpecTemplateDocument.builder()
                .id("t-watch").slug("smartwatch-specs").nameEn("Smartwatch specs").active(true).fields(List.of()).build();
        SpecTemplateDocument fridgeTmpl = SpecTemplateDocument.builder()
                .id("t-fridge").slug("fridge-specs").nameEn("Fridge specs").active(true).fields(List.of()).build();
        when(specTemplateRepository.findAll()).thenReturn(List.of(phoneTmpl, watchTmpl, fridgeTmpl));
    }

    @Test
    void resolvesPreviousSlugInheritedTemplateMixedChildrenAndValidatesSpecSecurity() {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("brand", "apple,samsung");
        params.add("spec.display_type", "oled,INJECTED_VALUE");
        params.add("spec.ram_gb", "8,16");
        params.add("specMin.ram_gb", "8");
        params.add("specMax.ram_gb", "24");
        params.add("spec.unknown_key", "hack");
        params.add("spec.chipset", "M4"); // TEXT cannot be filtered
        params.add("specMin.camera_mp", "48"); // filterable=false cannot be filtered

        ParsedSearchRequest req = criteriaSupport.parseSearchRequest(
                "  iPhone ", "mobile-phones", BigDecimal.TEN, new BigDecimal("99999"),
                true, null, new BigDecimal("4"), null, "en", -2, 100, params
        );

        assertEquals("phones", req.resolvedCategory().getSlug());
        assertNotNull(req.categoryContext());
        assertEquals("phones", req.categoryContext().slug());
        assertTrue(req.categoryContext().hasMixedChildTemplates());
        assertEquals("relevance", req.sort());
        assertEquals(0, req.page());
        assertEquals(48, req.size());
        assertEquals(2, req.brandSlugs().size());

        // Only filterable display_type (canonical "OLED") and ram_gb survive
        assertEquals(2, req.specFilters().size());
        assertEquals(List.of("OLED"), req.specFiltersByKey().get("display_type").selectedValues());
        assertEquals(List.of("8", "16"), req.specFiltersByKey().get("ram_gb").selectedValues());
        assertEquals(new BigDecimal("8"), req.specFiltersByKey().get("ram_gb").min());

        // Inherited template for flagship-phones
        ParsedSearchRequest childReq = criteriaSupport.parseSearchRequest(
                null, "flagship-phones", null, null, null, null, null, "relevance", "en", 0, 12, null
        );
        assertEquals("phones", childReq.categoryContext().inheritedFromCategorySlug());
        assertEquals("featured", childReq.sort()); // relevance never used when q blank
        assertFalse(childReq.categoryContext().hasMixedChildTemplates());

        // Appliances has mixed children & no own template
        ParsedSearchRequest applReq = criteriaSupport.parseSearchRequest(
                null, "appliances", null, null, null, null, null, null, "en", 0, 12, null
        );
        assertTrue(applReq.categoryContext().hasMixedChildTemplates());
        assertNull(applReq.categoryContext().specTemplateName());

        // "all" category ignored
        ParsedSearchRequest allReq = criteriaSupport.parseSearchRequest(
                null, "all", null, null, null, null, null, null, "en", 0, 12, null
        );
        assertNull(allReq.resolvedCategory());
        assertFalse(allReq.unknownOrInactiveCategory());
    }

    @Test
    void enforcesBoundsOnFilterCountsPricesAndRatings() {
        MultiValueMap<String, String> tooManySpecs = new LinkedMultiValueMap<>();
        for (int i = 0; i < 16; i++) {
            tooManySpecs.add("spec.k" + i, "v");
        }
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, "phones", null, null, null, null, null, null, "en", 0, 12, tooManySpecs
        ));

        MultiValueMap<String, String> tooManyBrands = new LinkedMultiValueMap<>();
        for (int i = 0; i < 21; i++) {
            tooManyBrands.add("brand", "b" + i);
        }
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, null, null, null, null, null, null, null, "en", 0, 12, tooManyBrands
        ));

        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, null, new BigDecimal("-1"), null, null, null, null, null, "en", 0, 12, null
        ));
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, null, null, null, null, null, new BigDecimal("5.5"), null, "en", 0, 12, null
        ));
    }

    @Test
    void rejectsScientificNotationHeapExhaustionAndOversizedFilterPayloads() {
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, null, new BigDecimal("1E+10000000"), null, null, null, null, null, "en", 0, 12, null
        ));
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, null, null, new BigDecimal("1E-10000000"), null, null, null, null, "en", 0, 12, null
        ));

        ParsedSearchRequest zeroNormalized = criteriaSupport.parseSearchRequest(
                null, null, new BigDecimal("0E-10000000"), null, null, null, null, null, "en", 0, 12, null
        );
        assertEquals(BigDecimal.ZERO, zeroNormalized.minPrice());
        assertEquals("0", zeroNormalized.minPrice().toPlainString());

        MultiValueMap<String, String> extremeSpecMin = new LinkedMultiValueMap<>();
        extremeSpecMin.add("specMin.ram_gb", "1E+10000000");
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, "phones", null, null, null, null, null, null, "en", 0, 12, extremeSpecMin
        ));

        MultiValueMap<String, String> tinySpecMax = new LinkedMultiValueMap<>();
        tinySpecMax.add("specMax.ram_gb", "1E-10000000");
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, "phones", null, null, null, null, null, null, "en", 0, 12, tinySpecMax
        ));

        MultiValueMap<String, String> oversizedBrandParam = new LinkedMultiValueMap<>();
        oversizedBrandParam.add("brand", "a,".repeat(300));
        assertThrows(AppException.class, () -> criteriaSupport.parseSearchRequest(
                null, null, null, null, null, null, null, null, "en", 0, 12, oversizedBrandParam
        ));
    }
}
