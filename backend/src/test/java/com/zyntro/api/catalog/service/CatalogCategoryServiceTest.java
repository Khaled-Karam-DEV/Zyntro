package com.zyntro.api.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.AdminCategoryDto;
import com.zyntro.api.catalog.dto.CategoryDetailDto;
import com.zyntro.api.catalog.dto.CategoryMoveRequest;
import com.zyntro.api.catalog.dto.CategoryRequest;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogCategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private SpecTemplateRepository specTemplateRepository;
    @Mock
    private BrandRepository brandRepository;
    @Mock
    private CatalogProductUsageChecker productUsageChecker;

    private CatalogCategoryService service;

    @BeforeEach
    void setUp() {
        CatalogCacheService passThroughCache = new CatalogCacheService() {
            @Override
            public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
                return loader.get();
            }

            @Override
            public void evictAll() {
            }
        };
        CatalogBrandService brandService = new CatalogBrandService(brandRepository, categoryRepository, passThroughCache, productUsageChecker);
        service = new CatalogCategoryService(
                categoryRepository,
                specTemplateRepository,
                brandService,
                new SpecValidationService(),
                passThroughCache,
                productUsageChecker
        );
    }

    @Test
    void createCategoryRejectsDepthGreaterThan3AndNormalizesSlug() {
        CategoryDocument l3 = CategoryDocument.builder().id("c3").slug("leaf").level(3).ancestors(List.of("c1", "c2")).build();
        when(categoryRepository.findBySlug("l4-node")).thenReturn(Optional.empty());
        when(categoryRepository.findByPreviousSlugsContaining("l4-node")).thenReturn(Optional.empty());
        when(categoryRepository.findById("c3")).thenReturn(Optional.of(l3));

        CategoryRequest req = new CategoryRequest(
                " L4-Node ", "c3", "Too Deep", "عميق جداً", null, null,
                "smartphone", null, null, 1, true, null
        );
        AppException ex = assertThrows(AppException.class, () -> service.createCategory(req));
        assertEquals("MAX_DEPTH_EXCEEDED", ex.getErrorCode());
    }

    @Test
    void moveCategoryBlocksCyclesAndDepthOverflowAndRecomputesSubtreeAncestors() {
        CategoryDocument root = CategoryDocument.builder().id("phones").slug("phones").level(1).ancestors(List.of()).active(true).build();
        CategoryDocument flagships = CategoryDocument.builder()
                .id("flagships").slug("flagships").parentId("phones").level(2).ancestors(List.of("phones")).active(true).build();
        CategoryDocument leaf = CategoryDocument.builder()
                .id("5g").slug("5g").parentId("flagships").level(3).ancestors(List.of("phones", "flagships")).active(true).build();

        // Cycle check: moving "phones" under descendant "leaf"
        when(categoryRepository.findById("phones")).thenReturn(Optional.of(root));
        when(categoryRepository.findAllByAncestorsContaining("phones")).thenReturn(List.of(flagships, leaf));
        assertEquals("CATEGORY_CYCLE", assertThrows(
                AppException.class,
                () -> service.moveCategory("phones", new CategoryMoveRequest("5g", null, null))
        ).getErrorCode());

        // Depth overflow: moving level-2 node with level-3 child under another level-2 node (total depth 4)
        CategoryDocument otherL2 = CategoryDocument.builder()
                .id("other-l2").slug("other-l2").parentId("phones").level(2).ancestors(List.of("phones")).build();
        when(categoryRepository.findById("flagships")).thenReturn(Optional.of(flagships));
        when(categoryRepository.findAllByAncestorsContaining("flagships")).thenReturn(List.of(leaf));
        when(categoryRepository.findById("other-l2")).thenReturn(Optional.of(otherL2));
        assertEquals("MAX_DEPTH_EXCEEDED", assertThrows(
                AppException.class,
                () -> service.moveCategory("flagships", new CategoryMoveRequest("other-l2", null, null))
        ).getErrorCode());

        // Valid move: moving "flagships" (+ child "5g") to root ("laptops" replaced by null) becomes level 1 + level 2
        when(categoryRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        AdminCategoryDto moved = service.moveCategory("flagships", new CategoryMoveRequest(null, 5, null));
        assertEquals(1, moved.level());
        assertTrue(moved.ancestors().isEmpty());
        assertEquals(2, leaf.getLevel());
        assertEquals(List.of("flagships"), leaf.getAncestors());
        verify(categoryRepository).saveAll(anyList());
        verify(productUsageChecker).onCategoryReparented(eq("flagships"), eq(Set.of("phones")));
    }

    @Test
    void categoryDetailResolvesInheritedVsOverriddenTemplatesActiveAncestorsAndPreviousSlugs() {
        CategoryDocument phones = CategoryDocument.builder()
                .id("phones").slug("phones").level(1).ancestors(List.of()).active(true)
                .nameEn("Smartphones").nameAr("الهواتف الذكية").iconKey("smartphone")
                .specTemplateId("tmpl-phone").build();
        CategoryDocument leaf = CategoryDocument.builder()
                .id("leaf-5g").slug("5g-flagships").previousSlugs(List.of("old-5g")).parentId("phones")
                .level(2).ancestors(List.of("phones")).active(true)
                .nameEn("5G Flagships").nameAr("هواتف 5G").iconKey("smartphone")
                .specTemplateId(null).build();
        CategoryDocument watch = CategoryDocument.builder()
                .id("watch").slug("smartwatches").parentId("phones").level(2).ancestors(List.of("phones")).active(true)
                .nameEn("Smartwatches").nameAr("ساعات ذكية").iconKey("smartwatch")
                .specTemplateId("tmpl-watch").build();

        SpecTemplateDocument phoneTmpl = SpecTemplateDocument.builder()
                .id("tmpl-phone").slug("smartphone-specs").nameEn("Phone").nameAr("هاتف").active(true).schemaVersion(1)
                .fields(List.of(SpecFieldDefinition.builder().key("ram_gb").labelEn("RAM").labelAr("الرام")
                        .groupEn("Perf").groupAr("الأداء").dataType(SpecFieldType.NUMBER).build()))
                .build();
        SpecTemplateDocument watchTmpl = SpecTemplateDocument.builder()
                .id("tmpl-watch").slug("smartwatch-specs").nameEn("Watch").nameAr("ساعة").active(true).schemaVersion(1)
                .fields(List.of()).build();

        BrandDocument samsung = BrandDocument.builder()
                .id("b-sam").slug("samsung").nameEn("Samsung").nameAr("سامسونج")
                .categorySlugs(List.of("phones")).featured(true).active(true).build();

        when(categoryRepository.findBySlug("old-5g")).thenReturn(Optional.empty());
        when(categoryRepository.findByPreviousSlugsContaining("old-5g")).thenReturn(Optional.of(leaf));
        when(categoryRepository.findAllByIdIn(List.of("phones"))).thenReturn(List.of(phones));
        when(specTemplateRepository.findById("tmpl-phone")).thenReturn(Optional.of(phoneTmpl));
        when(brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc()).thenReturn(List.of(samsung));
        when(categoryRepository.findAllByAncestorsContainingAndActiveTrueOrderBySortOrderAscNameEnAsc("leaf-5g"))
                .thenReturn(List.of());
        when(categoryRepository.findAllByAncestorsContainingAndActiveTrueOrderBySortOrderAscNameEnAsc("watch"))
                .thenReturn(List.of());

        CategoryDetailDto detailViaOldSlug = service.getCategoryDetail("old-5g", "ar");
        assertEquals("5g-flagships", detailViaOldSlug.canonicalSlug());
        assertEquals("phones", detailViaOldSlug.inheritedFromCategorySlug());
        assertNotNull(detailViaOldSlug.resolvedSpecTemplate());
        assertEquals("smartphone-specs", detailViaOldSlug.resolvedSpecTemplate().slug());
        assertEquals(1, detailViaOldSlug.brands().size());
        assertEquals("سامسونج", detailViaOldSlug.brands().get(0).name());

        // Subcategory override ignores ancestor template
        when(categoryRepository.findBySlug("smartwatches")).thenReturn(Optional.of(watch));
        when(specTemplateRepository.findById("tmpl-watch")).thenReturn(Optional.of(watchTmpl));
        CategoryDetailDto watchDetail = service.getCategoryDetail("smartwatches", "en");
        assertEquals("smartwatch-specs", watchDetail.resolvedSpecTemplate().slug());
        assertNull(watchDetail.inheritedFromCategorySlug());

        // Disabled parent hides active child
        phones.setActive(false);
        assertEquals("CATEGORY_NOT_FOUND", assertThrows(
                AppException.class,
                () -> service.getCategoryDetail("smartwatches", "en")
        ).getErrorCode());
    }

    @Test
    void deleteBlocksChildrenOrProductsAndUpdateChecksOptimisticVersion() {
        CategoryDocument parent = CategoryDocument.builder().id("p1").slug("phones").version(2L).build();
        when(categoryRepository.findById("p1")).thenReturn(Optional.of(parent));
        when(categoryRepository.existsByParentId("p1")).thenReturn(true);
        assertEquals("CATEGORY_HAS_CHILDREN", assertThrows(AppException.class, () -> service.deleteCategory("p1")).getErrorCode());

        CategoryDocument withProducts = CategoryDocument.builder().id("p2").slug("tvs").productCount(5).version(1L).build();
        when(categoryRepository.findById("p2")).thenReturn(Optional.of(withProducts));
        when(categoryRepository.existsByParentId("p2")).thenReturn(false);
        assertEquals("CATEGORY_HAS_PRODUCTS", assertThrows(AppException.class, () -> service.deleteCategory("p2")).getErrorCode());

        CategoryDocument liveLinked = CategoryDocument.builder().id("p3").slug("audio").productCount(0).version(1L).build();
        when(categoryRepository.findById("p3")).thenReturn(Optional.of(liveLinked));
        when(categoryRepository.existsByParentId("p3")).thenReturn(false);
        when(productUsageChecker.hasProductsInCategory("p3")).thenReturn(true);
        assertEquals("CATEGORY_HAS_PRODUCTS", assertThrows(AppException.class, () -> service.deleteCategory("p3")).getErrorCode());

        lenient().when(specTemplateRepository.existsById(any())).thenReturn(true);
        CategoryRequest staleUpdate = new CategoryRequest(
                "phones", null, "Phones", "هواتف", null, null,
                "smartphone", null, null, 1, true, 1L
        );
        assertThrows(OptimisticLockingFailureException.class, () -> service.updateCategory("p1", staleUpdate));
        assertThrows(OptimisticLockingFailureException.class, () -> service.setActive("p1", false, true, 1L));
    }

    @Test
    void updateCategoryCapsPreviousSlugsAtTenEntries() {
        List<String> existingPrevious = List.of("s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8", "s9", "s10");
        CategoryDocument existing = CategoryDocument.builder()
                .id("c1").slug("current-slug").previousSlugs(existingPrevious).level(1).ancestors(List.of()).version(1L).build();
        when(categoryRepository.findById("c1")).thenReturn(Optional.of(existing));
        when(categoryRepository.findBySlug("new-slug")).thenReturn(Optional.empty());
        when(categoryRepository.findByPreviousSlugsContaining("new-slug")).thenReturn(Optional.empty());
        when(categoryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AdminCategoryDto updated = service.updateCategory("c1", new CategoryRequest(
                "new-slug", null, "New", "جديد", null, null, "smartphone", null, null, 1, true, 1L
        ));
        assertEquals(10, updated.previousSlugs().size());
        assertEquals("current-slug", updated.previousSlugs().get(9));
        assertEquals("s2", updated.previousSlugs().get(0));
    }
}
