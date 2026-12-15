package com.zyntro.api.product.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.catalog.service.CatalogBrandService;
import com.zyntro.api.catalog.service.CatalogCategoryService;
import com.zyntro.api.catalog.service.CatalogProductUsageChecker;
import com.zyntro.api.catalog.service.SpecValidationService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.media.service.ReferencedMediaKeyProvider;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.domain.WarrantyType;
import com.zyntro.api.product.dto.AdminProductDto;
import com.zyntro.api.product.dto.ProductDetailDto;
import com.zyntro.api.product.dto.ProductMediaRequest;
import com.zyntro.api.product.dto.ProductRequest;
import com.zyntro.api.product.dto.ProductStatusRequest;
import com.zyntro.api.product.dto.ProductVariantRequest;
import com.zyntro.api.product.dto.ProductWarrantyRequest;
import com.zyntro.api.product.dto.VariantOptionRequest;
import com.zyntro.api.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private BrandRepository brandRepository;
    @Mock
    private SpecTemplateRepository specTemplateRepository;
    @Mock
    private MediaStorageService mediaStorageService;
    @Mock
    private ReferencedMediaKeyProvider referencedMediaKeyProvider;
    @Mock
    private CatalogProductUsageChecker productUsageChecker;
    @Mock
    private MongoTemplate mongoTemplate;

    private ProductService productService;
    private CategoryDocument rootCat;
    private CategoryDocument leafCat;
    private BrandDocument appleBrand;
    private SpecTemplateDocument phoneTemplate;

    @BeforeEach
    void setUp() {
        CatalogCacheService passThrough = new CatalogCacheService() {
            @Override
            public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
                return loader.get();
            }

            @Override
            public void evictAll() {
            }
        };
        CatalogBrandService brandService = new CatalogBrandService(brandRepository, categoryRepository, passThrough, productUsageChecker);
        SpecValidationService specValidator = new SpecValidationService();
        CatalogCategoryService categoryService = new CatalogCategoryService(
                categoryRepository, specTemplateRepository, brandService, specValidator, passThrough, productUsageChecker
        );
        productService = new ProductService(
                productRepository,
                categoryRepository,
                brandRepository,
                specTemplateRepository,
                categoryService,
                specValidator,
                mediaStorageService,
                passThrough,
                referencedMediaKeyProvider,
                mongoTemplate
        );

        rootCat = CategoryDocument.builder()
                .id("cat-phones").slug("phones").level(1).ancestors(List.of())
                .nameEn("Smartphones").nameAr("الهواتف الذكية").specTemplateId("tmpl-phone").active(true).build();
        leafCat = CategoryDocument.builder()
                .id("cat-5g").slug("5g-flagships").parentId("cat-phones").level(2).ancestors(List.of("cat-phones"))
                .nameEn("5G Phones").nameAr("هواتف 5G").active(true).build();
        appleBrand = BrandDocument.builder()
                .id("brand-apple").slug("apple").nameEn("Apple").nameAr("أبل").active(true).build();
        phoneTemplate = SpecTemplateDocument.builder()
                .id("tmpl-phone").slug("smartphone-specs").schemaVersion(1).active(true)
                .fields(List.of(
                        SpecFieldDefinition.builder().key("ram_gb").labelEn("RAM").labelAr("الذاكرة")
                                .groupEn("Performance").groupAr("الأداء").dataType(SpecFieldType.NUMBER)
                                .unitEn("GB").required(true).minValue(BigDecimal.ONE).maxValue(new BigDecimal("64")).sortOrder(1).build()
                ))
                .build();

        lenient().when(mediaStorageService.normalizeAndValidateKey(any())).thenAnswer(inv -> ((String) inv.getArgument(0)).trim().toLowerCase());
        lenient().when(mediaStorageService.buildPublicUrl(any())).thenAnswer(inv -> "http://localhost:9000/zyntro-media/" + inv.getArgument(0));
    }

    @Test
    void createProductValidatesSpecsSkusPricingAndNullableWarranty() {
        when(productRepository.findBySlug("iphone-16-pro")).thenReturn(Optional.empty());
        when(productRepository.findByPreviousSlugsContaining("iphone-16-pro")).thenReturn(Optional.empty());
        when(categoryRepository.findById("cat-5g")).thenReturn(Optional.of(leafCat));
        when(categoryRepository.findAllByIdIn(List.of("cat-phones"))).thenReturn(List.of(rootCat));
        when(brandRepository.findById("brand-apple")).thenReturn(Optional.of(appleBrand));
        when(specTemplateRepository.findById("tmpl-phone")).thenReturn(Optional.of(phoneTemplate));
        when(productRepository.existsByVariantsSku("IPH16-256")).thenReturn(false);
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Missing required spec fails on PUBLISHED, succeeds on DRAFT
        ProductRequest draftPartial = new ProductRequest(
                "iPhone-16-Pro", "cat-5g", "brand-apple", "A3293",
                "iPhone 16 Pro", "iPhone 16 Pro", "Short", "ملخص", "Desc", "وصف",
                ProductStatus.DRAFT, true,
                List.of(new ProductMediaRequest("products/uploads/2026/12/a.png", "Alt", "وصف", 0, true)),
                List.of(new ProductVariantRequest(
                        null, " iph16-256 ", "256 GB / Black", "256 GB / أسود",
                        List.of(new VariantOptionRequest("Storage", "التخزين", "256 GB", "256 GB")),
                        new BigDecimal("56999"), new BigDecimal("59999"), 10, true, true, List.of("products/uploads/2026/12/a.png")
                )),
                Map.of(),
                List.of(ProductKeyFeatureGroup.builder()
                        .titleEn("Display")
                        .titleAr("الشاشة")
                        .bulletsEn(List.of("6.3 inch Super Retina XDR"))
                        .bulletsAr(List.of("شاشة 6.3 بوصة Super Retina XDR"))
                        .build()),
                null,
                null
        );
        AdminProductDto savedDraft = productService.createProduct(draftPartial);
        assertEquals("iphone-16-pro", savedDraft.slug());
        assertEquals("IPH16-256", savedDraft.variants().get(0).getSku());
        assertEquals(1, savedDraft.keyFeatures().size());
        assertNull(savedDraft.warranty());
        assertTrue(savedDraft.hasDiscount());

        // Strict publish rejects missing required field ram_gb
        ProductRequest badPublish = new ProductRequest(
                "iphone-16-pro", "cat-5g", "brand-apple", "A3293",
                "iPhone 16 Pro", "iPhone 16 Pro", "Short", "ملخص", "Desc", "وصف",
                ProductStatus.PUBLISHED, true, draftPartial.gallery(),
                draftPartial.variants(), Map.of(), null, null, null
        );
        assertEquals("INVALID_PRODUCT_SPECS", assertThrows(AppException.class, () -> productService.createProduct(badPublish)).getErrorCode());

        // Invalid compareAtPrice <= price rejected
        ProductRequest badPricing = new ProductRequest(
                "iphone-16-pro", "cat-5g", "brand-apple", "A3293",
                "iPhone 16 Pro", "iPhone 16 Pro", "Short", "ملخص", "Desc", "وصف",
                ProductStatus.PUBLISHED, true, List.of(),
                List.of(new ProductVariantRequest(
                        null, "IPH16-256", "256 GB", "256 GB", List.of(),
                        new BigDecimal("50000"), new BigDecimal("49000"), 5, true, true, List.of()
                )),
                Map.of("ram_gb", 8),
                null,
                new ProductWarrantyRequest(12, WarrantyType.MANUFACTURER, "Apple", "Apple", "12 months", "12 شهرا"),
                null
        );
        assertEquals("INVALID_PRICING", assertThrows(AppException.class, () -> productService.createProduct(badPricing)).getErrorCode());

        // Duplicate SKU rejected
        when(productRepository.existsByVariantsSku("IPH16-256")).thenReturn(true);
        assertEquals("DUPLICATE_SKU", assertThrows(AppException.class, () -> productService.createProduct(draftPartial)).getErrorCode());
    }

    @Test
    void publicProductDetailEnforcesVisibilitySelectsInStockVariantAndResolvesPreviousSlug() {
        ProductDocument doc = ProductDocument.builder()
                .id("prod-1")
                .slug("iphone-16-pro")
                .previousSlugs(List.of("iphone-16-pro-old"))
                .categoryId("cat-5g")
                .categoryPathIds(List.of("cat-phones", "cat-5g"))
                .brandId("brand-apple")
                .modelNumber("A3293")
                .nameEn("iPhone 16 Pro")
                .nameAr("iPhone 16 Pro")
                .status(ProductStatus.PUBLISHED)
                .gallery(List.of(ProductMediaItem.builder().objectKey("products/seed/phones/a-1.png").primary(true).build()))
                .variants(List.of(
                        ProductVariant.builder().id("v1").sku("SKU-OOS").price(new BigDecimal("50000"))
                                .stockQuantity(0).active(true).defaultVariant(true).build(),
                        ProductVariant.builder().id("v2").sku("SKU-IN").price(new BigDecimal("55000"))
                                .stockQuantity(8).active(true).defaultVariant(false).build()
                ))
                .specs(Map.of("ram_gb", 8))
                .keyFeatures(List.of(ProductKeyFeatureGroup.builder()
                        .titleEn("Display")
                        .titleAr("الشاشة")
                        .bulletsEn(List.of("120 Hz ProMotion OLED"))
                        .bulletsAr(List.of("شاشة OLED بتردد 120 Hz"))
                        .build()))
                .specTemplateId("tmpl-phone")
                .warranty(null)
                .ratingSummary(RatingSummary.empty())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .version(2L)
                .build();

        when(productRepository.findBySlug("iphone-16-pro-old")).thenReturn(Optional.empty());
        when(productRepository.findByPreviousSlugsContaining("iphone-16-pro-old")).thenReturn(Optional.of(doc));
        when(brandRepository.findById("brand-apple")).thenReturn(Optional.of(appleBrand));
        when(categoryRepository.findById("cat-5g")).thenReturn(Optional.of(leafCat));
        when(categoryRepository.findAllByIdIn(List.of("cat-phones"))).thenReturn(List.of(rootCat));
        when(specTemplateRepository.findById("tmpl-phone")).thenReturn(Optional.of(phoneTemplate));

        ProductDetailDto detail = productService.getPublishedProductBySlug("iphone-16-pro-old", "ar");
        assertEquals("iphone-16-pro", detail.canonicalSlug());
        assertEquals("v2", detail.defaultSelectedVariantId());
        assertNull(detail.warranty());
        assertEquals("8 GB", detail.specGroups().get(0).items().get(0).displayValue());
        assertEquals(1, detail.keyFeatures().size());
        assertEquals("الشاشة", detail.keyFeatures().get(0).title());
        assertEquals(List.of("شاشة OLED بتردد 120 Hz"), detail.keyFeatures().get(0).bullets());

        // Disabled parent ancestor hides product
        rootCat.setActive(false);
        assertEquals("PRODUCT_NOT_FOUND", assertThrows(
                AppException.class,
                () -> productService.getPublishedProductBySlug("iphone-16-pro-old", "en")
        ).getErrorCode());

        // Version guard on status toggle
        when(productRepository.findById("prod-1")).thenReturn(Optional.of(doc));
        assertThrows(OptimisticLockingFailureException.class,
                () -> productService.updateProductStatus("prod-1", new ProductStatusRequest(ProductStatus.ARCHIVED, 1L)));

        // Delete cleans up unreferenced uploaded keys via targeted lookup & publishes delete event
        doc.setGallery(List.of(ProductMediaItem.builder().objectKey("products/uploads/2026/12/u.png").primary(true).build()));
        when(referencedMediaKeyProvider.findReferencedMediaKeysIn(Set.of("products/uploads/2026/12/u.png"))).thenReturn(Set.of());
        productService.deleteProduct("prod-1");
        verify(productRepository).delete(doc);
        verify(mediaStorageService).deleteObjectQuietly("products/uploads/2026/12/u.png");

        // Rejects duplicate caller-supplied variant IDs (H7)
        when(productRepository.findBySlug("dup-var-id")).thenReturn(Optional.empty());
        when(productRepository.findByPreviousSlugsContaining("dup-var-id")).thenReturn(Optional.empty());
        when(categoryRepository.findById("cat-5g")).thenReturn(Optional.of(leafCat));
        when(categoryRepository.findAllByIdIn(List.of("cat-phones"))).thenReturn(List.of(rootCat));
        when(brandRepository.findById("brand-apple")).thenReturn(Optional.of(appleBrand));
        ProductRequest dupVarReq = new ProductRequest(
                "dup-var-id", "cat-5g", "brand-apple", "A3293",
                "iPhone 16", "iPhone 16", "Short", "ملخص", "Desc", "وصف",
                ProductStatus.DRAFT, false, List.of(),
                List.of(
                        new ProductVariantRequest("same-id", "SKU-1", "A", "أ", List.of(),
                                new BigDecimal("1000"), null, 5, true, true, List.of()),
                        new ProductVariantRequest("same-id", "SKU-2", "B", "ب", List.of(),
                                new BigDecimal("2000"), null, 5, true, false, List.of())
                ),
                Map.of(), null, null, null
        );
        assertEquals("DUPLICATE_VARIANT_ID", assertThrows(
                AppException.class,
                () -> productService.createProduct(dupVarReq)
        ).getErrorCode());

        // Security S1: rejects oversized slugs and avoids Redis cache flooding on nonexistent slugs
        String tooLongSlug = "a".repeat(141);
        assertEquals("INVALID_SLUG", assertThrows(
                AppException.class,
                () -> productService.listPublishedProducts(tooLongSlug, null, null, null, "featured", "en", 0, 12)
        ).getErrorCode());

        CatalogCacheService failIfCached = new CatalogCacheService() {
            @Override
            public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
                throw new AssertionError("Should not cache unknown slugs or deep pages: " + keySuffix);
            }

            @Override
            public void evictAll() {
            }
        };
        CatalogBrandService brandService2 = new CatalogBrandService(brandRepository, categoryRepository, failIfCached, productUsageChecker);
        SpecValidationService specValidator2 = new SpecValidationService();
        CatalogCategoryService categoryService2 = new CatalogCategoryService(
                categoryRepository, specTemplateRepository, brandService2, specValidator2, failIfCached, productUsageChecker
        );
        ProductService strictCacheProductService = new ProductService(
                productRepository,
                categoryRepository,
                brandRepository,
                specTemplateRepository,
                categoryService2,
                specValidator2,
                mediaStorageService,
                failIfCached,
                referencedMediaKeyProvider,
                mongoTemplate
        );
        when(categoryRepository.findBySlug("unknown-flood-cat")).thenReturn(Optional.empty());
        when(categoryRepository.findByPreviousSlugsContaining("unknown-flood-cat")).thenReturn(Optional.empty());
        assertEquals(0, strictCacheProductService
                .listPublishedProducts("unknown-flood-cat", null, null, null, "featured", "en", 0, 12)
                .items()
                .size());

        when(brandRepository.existsBySlug("unknown-flood-brand")).thenReturn(false);
        assertEquals(0, strictCacheProductService
                .listPublishedProducts(null, "unknown-flood-brand", null, null, "featured", "en", 0, 12)
                .items()
                .size());
    }
}
