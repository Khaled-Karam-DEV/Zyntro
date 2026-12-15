package com.zyntro.api.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.BrandDto;
import com.zyntro.api.catalog.dto.BrandRequest;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogBrandServiceTest {

    @Mock
    private BrandRepository brandRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private CatalogProductUsageChecker productUsageChecker;

    private int evictions;
    private String lastCacheKey;
    private CatalogCacheService cache;
    private CatalogBrandService service;

    @BeforeEach
    void setUp() {
        evictions = 0;
        lastCacheKey = null;
        cache = new CatalogCacheService() {
            @Override
            public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
                lastCacheKey = keySuffix;
                return loader.get();
            }

            @Override
            public void evictAll() {
                evictions++;
            }
        };
        service = new CatalogBrandService(brandRepository, categoryRepository, cache, productUsageChecker);
    }

    @Test
    void getActiveBrandsMatchesCategoryOrAncestorAndLocalizes() {
        CategoryDocument root = CategoryDocument.builder().id("p1").slug("phones").build();
        CategoryDocument leaf = CategoryDocument.builder().id("c3").slug("5g-flagships").ancestors(List.of("p1")).build();
        BrandDocument apple = BrandDocument.builder()
                .id("b1").slug("apple").nameEn("Apple").nameAr("أبل")
                .categorySlugs(List.of("phones")).featured(true).active(true).build();
        BrandDocument bosch = BrandDocument.builder()
                .id("b2").slug("bosch").nameEn("Bosch").nameAr("بوش")
                .categorySlugs(List.of("appliances")).featured(false).active(true).build();

        when(brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc())
                .thenReturn(List.of(apple, bosch));
        when(categoryRepository.findBySlug("5g-flagships")).thenReturn(Optional.of(leaf));
        when(categoryRepository.findAllByIdIn(List.of("p1"))).thenReturn(List.of(root));

        List<BrandDto> brands = service.getActiveBrands("5g-flagships", "ar");
        assertEquals(1, brands.size());
        assertEquals("أبل", brands.get(0).name());
        assertEquals("brands:ar:all", lastCacheKey);

        // Disabled parent ancestor hides active child brands cleanly
        root.setActive(false);
        assertEquals(0, service.getActiveBrands("5g-flagships", "ar").size());

        // Disabled target category returns empty brand list
        root.setActive(true);
        leaf.setActive(false);
        assertEquals(0, service.getActiveBrands("5g-flagships", "ar").size());
    }

    @Test
    void deleteBrandGuardsLinkedBrandsAndDeletesUnused() {
        BrandDocument inUse = BrandDocument.builder()
                .id("b1").slug("samsung").categorySlugs(List.of("phones")).productCount(0).build();
        when(brandRepository.findById("b1")).thenReturn(Optional.of(inUse));
        assertEquals("BRAND_IN_USE", assertThrows(AppException.class, () -> service.deleteBrand("b1")).getErrorCode());

        BrandDocument withLiveProducts = BrandDocument.builder()
                .id("b3").slug("live-brand").categorySlugs(List.of()).productCount(0).build();
        when(brandRepository.findById("b3")).thenReturn(Optional.of(withLiveProducts));
        when(productUsageChecker.hasProductsForBrand("b3")).thenReturn(true);
        assertEquals("BRAND_IN_USE", assertThrows(AppException.class, () -> service.deleteBrand("b3")).getErrorCode());

        BrandDocument unused = BrandDocument.builder().id("b2").slug("unused").categorySlugs(List.of()).productCount(0).build();
        when(brandRepository.findById("b2")).thenReturn(Optional.of(unused));
        when(productUsageChecker.hasProductsForBrand("b2")).thenReturn(false);
        service.deleteBrand("b2");
        verify(brandRepository).delete(unused);
        assertEquals(1, evictions);
    }

    @Test
    void createBrandRejectsDuplicateSlug() {
        when(brandRepository.existsBySlug("apple")).thenReturn(true);
        BrandRequest req = new BrandRequest(
                "apple", "Apple", "أبل", null, "US", null, null, List.of("phones"), true, 1, true, null
        );
        assertEquals("SLUG_IN_USE", assertThrows(AppException.class, () -> service.createBrand(req)).getErrorCode());
    }
}
