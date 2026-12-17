package com.zyntro.api.search.sync;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.BrandRequest;
import com.zyntro.api.catalog.dto.CategoryMoveRequest;
import com.zyntro.api.catalog.dto.CategoryRequest;
import com.zyntro.api.catalog.dto.SpecFieldRequest;
import com.zyntro.api.catalog.dto.SpecTemplateRequest;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.catalog.service.CatalogBrandService;
import com.zyntro.api.catalog.service.CatalogCategoryService;
import com.zyntro.api.catalog.service.CatalogProductUsageChecker;
import com.zyntro.api.catalog.service.SpecTemplateService;
import com.zyntro.api.catalog.service.SpecValidationService;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.media.service.ReferencedMediaKeyProvider;
import com.zyntro.api.notification.config.NotificationProperties;
import com.zyntro.api.notification.retry.ExponentialBackoffRetryExecutor;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.dto.ProductRequest;
import com.zyntro.api.product.dto.ProductStatusRequest;
import com.zyntro.api.product.dto.ProductVariantRequest;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.service.ProductDeletedEvent;
import com.zyntro.api.product.service.ProductService;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.service.ProductIndexMapper;
import com.zyntro.api.search.service.SearchSyncService;
import com.zyntro.api.search.sync.SearchSyncEvents.BrandSearchSyncEvent;
import com.zyntro.api.search.sync.SearchSyncEvents.CategorySearchSyncEvent;
import com.zyntro.api.search.sync.SearchSyncEvents.ProductSearchSyncEvent;
import com.zyntro.api.search.sync.SearchSyncEvents.SpecTemplateSearchSyncEvent;
import com.zyntro.api.search.typesense.TypesenseClient;
import com.zyntro.api.search.typesense.TypesenseModels.ImportSummary;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogSearchEventHooksTest {

    @Test
    void catalogAndProductServicesPublishNonBreakingSearchEvents() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        CatalogCacheService passThroughCache = new CatalogCacheService() {
            @Override
            public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
                return loader.get();
            }

            @Override
            public void evictAll() {
            }
        };

        CategoryRepository catRepo = mock(CategoryRepository.class);
        BrandRepository brandRepo = mock(BrandRepository.class);
        SpecTemplateRepository tmplRepo = mock(SpecTemplateRepository.class);
        CatalogProductUsageChecker usageChecker = mock(CatalogProductUsageChecker.class);

        CatalogBrandService brandService = new CatalogBrandService(brandRepo, catRepo, passThroughCache, usageChecker, publisher);
        CatalogCategoryService categoryService = new CatalogCategoryService(
                catRepo, tmplRepo, brandService, new SpecValidationService(), passThroughCache, usageChecker, publisher
        );
        SpecTemplateService templateService = new SpecTemplateService(
                tmplRepo, catRepo, new SpecValidationService(), passThroughCache, publisher
        );

        // Brand update publishes BrandSearchSyncEvent
        BrandDocument brand = BrandDocument.builder().id("b1").slug("apple").nameEn("Apple").nameAr("أبل").active(true).version(1L).build();
        when(brandRepo.findById("b1")).thenReturn(Optional.of(brand));
        when(brandRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        brandService.updateBrand("b1", new BrandRequest(
                "apple", "Apple Inc", "أبل", null, "US", null, null, List.of(), true, 1, true, 1L
        ));
        verify(publisher).publishEvent(new BrandSearchSyncEvent("b1"));

        // Category update, move, setActive publish CategorySearchSyncEvent
        CategoryDocument cat = CategoryDocument.builder()
                .id("c1").slug("phones").nameEn("Phones").nameAr("هواتف")
                .level(1).ancestors(List.of()).active(true).version(1L).build();
        when(catRepo.findById("c1")).thenReturn(Optional.of(cat));
        when(catRepo.findAllByAncestorsContaining("c1")).thenReturn(List.of());
        when(catRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        categoryService.updateCategory("c1", new CategoryRequest(
                "phones", null, "Phones", "هواتف", null, null, "phone", null, null, 1, true, 1L
        ));
        categoryService.moveCategory("c1", new CategoryMoveRequest(null, 2, 1L));
        categoryService.setActive("c1", false, false, 1L);
        verify(publisher, times(3)).publishEvent(new CategorySearchSyncEvent("c1"));

        // SpecTemplate update publishes SpecTemplateSearchSyncEvent only when fieldsModified
        SpecFieldDefinition oldField = SpecFieldDefinition.builder()
                .key("ram_gb").labelEn("RAM").labelAr("الرام").groupEn("Perf").groupAr("الأداء")
                .dataType(SpecFieldType.NUMBER).unitEn("GB").unitAr("جيجا")
                .required(true).filterable(true).comparable(true).allowedValues(List.of())
                .minValue(BigDecimal.ONE).maxValue(BigDecimal.TEN).sortOrder(1).build();
        SpecTemplateDocument tmpl = SpecTemplateDocument.builder()
                .id("t1").slug("phone-specs").nameEn("Phone").nameAr("هاتف")
                .schemaVersion(1).active(true).version(1L).fields(List.of(oldField)).build();
        when(tmplRepo.findById("t1")).thenReturn(Optional.of(tmpl));
        when(tmplRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SpecFieldRequest sameReq = new SpecFieldRequest(
                "ram_gb", "RAM", "الرام", "Perf", "الأداء", SpecFieldType.NUMBER,
                "GB", "جيجا", true, true, true, null, BigDecimal.ONE, BigDecimal.TEN, 1
        );
        templateService.updateTemplate("t1", new SpecTemplateRequest(
                "phone-specs", "Phone Updated", "هاتف", null, null, true, List.of(sameReq), 1L
        ));
        verify(publisher, times(0)).publishEvent(new SpecTemplateSearchSyncEvent("t1"));

        SpecFieldRequest addedFieldReq = new SpecFieldRequest(
                "storage_gb", "Storage", "التخزين", "Perf", "الأداء", SpecFieldType.NUMBER,
                "GB", "جيجا", false, true, true, null, BigDecimal.ONE, BigDecimal.valueOf(2048), 2
        );
        templateService.updateTemplate("t1", new SpecTemplateRequest(
                "phone-specs", "Phone Updated", "هاتف", null, null, true, List.of(sameReq, addedFieldReq), 1L
        ));
        verify(publisher, times(1)).publishEvent(new SpecTemplateSearchSyncEvent("t1"));

        // ProductService create(PUBLISHED), update, status, rating, delete hooks
        ProductRepository prodRepo = mock(ProductRepository.class);
        MediaStorageService mediaStorage = mock(MediaStorageService.class);
        ReferencedMediaKeyProvider refMedia = mock(ReferencedMediaKeyProvider.class);
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);

        ProductService productService = new ProductService(
                prodRepo, catRepo, brandRepo, tmplRepo, categoryService, new SpecValidationService(),
                mediaStorage, passThroughCache, refMedia, mongoTemplate, publisher
        );

        cat.setActive(true);
        cat.setSpecTemplateId(null);
        String prodId = UUID.randomUUID().toString();
        ProductDocument existingProd = ProductDocument.builder()
                .id(prodId).slug("iphone-16").categoryId("c1").brandId("b1")
                .nameEn("iPhone 16").nameAr("آيفون 16").status(ProductStatus.DRAFT).version(1L)
                .variants(List.of(ProductVariant.builder().id("v1").sku("IPH16").price(BigDecimal.TEN).stockQuantity(5).active(true).build()))
                .specs(Map.of()).build();

        when(prodRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(prodRepo.findById(prodId)).thenReturn(Optional.of(existingProd));

        ProductRequest pubReq = new ProductRequest(
                "iphone-16-new", "c1", "b1", null, "iPhone 16", "آيفون 16",
                null, null, null, null, ProductStatus.PUBLISHED, true, List.of(),
                List.of(new ProductVariantRequest("v1", "IPH16NEW", null, null, List.of(), BigDecimal.TEN, null, 5, true, true, List.of())),
                Map.of(), List.of(), null, null
        );
        var created = productService.createProduct(pubReq);
        verify(publisher).publishEvent(new ProductSearchSyncEvent(created.id()));

        productService.updateProduct(prodId, new ProductRequest(
                "iphone-16", "c1", "b1", null, "iPhone 16", "آيفون 16",
                null, null, null, null, ProductStatus.PUBLISHED, true, List.of(),
                List.of(new ProductVariantRequest("v1", "IPH16", null, null, List.of(), BigDecimal.TEN, null, 5, true, true, List.of())),
                Map.of(), List.of(), null, 1L
        ));
        productService.updateProductStatus(prodId, new ProductStatusRequest(ProductStatus.ARCHIVED, 1L));
        productService.updateRatingSummaryAtomically(prodId, RatingSummary.empty());
        verify(publisher, times(3)).publishEvent(new ProductSearchSyncEvent(prodId));

        productService.deleteProduct(prodId);
        verify(publisher).publishEvent(new ProductDeletedEvent(UUID.fromString(prodId)));
    }

    @Test
    void batchSyncHandlesCategorySubtreeBrandAndSpecTemplateChanges() {
        TypesenseClient typesenseClient = mock(TypesenseClient.class);
        ProductRepository prodRepo = mock(ProductRepository.class);
        CategoryRepository catRepo = mock(CategoryRepository.class);
        BrandRepository brandRepo = mock(BrandRepository.class);
        SpecTemplateRepository tmplRepo = mock(SpecTemplateRepository.class);
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        MediaStorageService mediaStorage = mock(MediaStorageService.class);

        SearchProperties props = new SearchProperties(
                true, "http://localhost:8108", "key", "zyntro_products", 1000, 2000, true, null
        );
        ExponentialBackoffRetryExecutor retry = new ExponentialBackoffRetryExecutor(
                new NotificationProperties(null, null, new NotificationProperties.Retry(2, 1, 1.0), null),
                ms -> {}
        );
        SearchSyncService sync = new SearchSyncService(
                props, typesenseClient, new ProductIndexMapper(mediaStorage), prodRepo, catRepo,
                brandRepo, tmplRepo, mongoTemplate, retry
        );

        CategoryDocument root = CategoryDocument.builder()
                .id("c-root").slug("phones").nameEn("Phones").nameAr("هواتف")
                .ancestors(List.of()).specTemplateId("t1").active(true).build();
        CategoryDocument child = CategoryDocument.builder()
                .id("c-child").slug("5g").nameEn("5G").nameAr("5G")
                .ancestors(List.of("c-root")).active(true).build();
        BrandDocument apple = BrandDocument.builder()
                .id("b1").slug("apple").nameEn("Apple").nameAr("أبل").active(true).build();
        SpecTemplateDocument tmpl = SpecTemplateDocument.builder()
                .id("t1").slug("s").active(true).fields(List.of()).build();

        ProductDocument visible = ProductDocument.builder()
                .id("p-vis").slug("p-vis").categoryId("c-child").brandId("b1")
                .nameEn("Visible").nameAr("مرئي").status(ProductStatus.PUBLISHED)
                .variants(List.of()).minPrice(BigDecimal.TEN).maxPrice(BigDecimal.TEN).build();
        ProductDocument draft = ProductDocument.builder()
                .id("p-draft").slug("p-draft").categoryId("c-child").brandId("b1")
                .nameEn("Draft").nameAr("مسودة").status(ProductStatus.DRAFT)
                .variants(List.of()).minPrice(BigDecimal.TEN).maxPrice(BigDecimal.TEN).build();

        when(typesenseClient.getAliasCollection("zyntro_products")).thenReturn(Optional.of("zyntro_products_v1"));
        when(catRepo.findAll()).thenReturn(List.of(root, child));
        when(catRepo.findAllByAncestorsContaining("c-root")).thenReturn(List.of(child));
        when(brandRepo.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc()).thenReturn(List.of(apple));
        when(tmplRepo.findAll()).thenReturn(List.of(tmpl));
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of(visible, draft));
        when(typesenseClient.importDocumentsJsonl(eq("zyntro_products"), anyList())).thenReturn(new ImportSummary(1L, 0L));

        sync.syncCategorySubtree("c-root");
        sync.syncBrand("b1");
        sync.syncSpecTemplate("t1");

        verify(typesenseClient, times(3)).importDocumentsJsonl(eq("zyntro_products"), anyList());
        verify(typesenseClient, times(3)).deleteDocumentsByIds("zyntro_products", List.of("p-draft"));
    }
}
