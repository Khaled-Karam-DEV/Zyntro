package com.zyntro.api.product.service;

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
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.ProductWarranty;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.domain.VariantOption;
import com.zyntro.api.product.domain.WarrantyType;
import com.zyntro.api.product.dto.ProductComparisonDto;
import com.zyntro.api.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductComparisonServiceTest {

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
    private CatalogCacheService cacheService;

    private ProductComparisonService service;

    @BeforeEach
    void setUp() {
        service = new ProductComparisonService(
                productRepository,
                categoryRepository,
                brandRepository,
                specTemplateRepository,
                mediaStorageService,
                cacheService
        );
        lenient().when(cacheService.getOrLoad(anyString(), any(TypeReference.class), any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(2)).get());
        lenient().when(mediaStorageService.buildPublicUrl(anyString()))
                .thenAnswer(inv -> "http://localhost:9000/zyntro-media/" + inv.getArgument(0));
    }

    @Test
    void comparesSameTemplateProductsWithCanonicalDifferenceDetectionAndCallerOrder() {
        CategoryDocument root = CategoryDocument.builder().id("cat-root").slug("mobiles").nameEn("Mobiles").active(true).build();
        CategoryDocument leaf = CategoryDocument.builder().id("cat-phones").slug("smartphones").nameEn("Smartphones")
                .ancestors(List.of("cat-root")).active(true).build();
        BrandDocument apple = BrandDocument.builder().id("b-apple").slug("apple").nameEn("Apple").active(true).build();
        BrandDocument samsung = BrandDocument.builder().id("b-samsung").slug("samsung").nameEn("Samsung").active(true).build();

        SpecTemplateDocument tpl = SpecTemplateDocument.builder()
                .id("tpl-phones")
                .slug("smartphones")
                .fields(List.of(
                        SpecFieldDefinition.builder().key("storage_gb").labelEn("Storage").groupEn("Memory")
                                .dataType(SpecFieldType.NUMBER).unitEn("GB").comparable(true).sortOrder(1).build(),
                        SpecFieldDefinition.builder().key("screen_size").labelEn("Screen Size").groupEn("Display")
                                .dataType(SpecFieldType.NUMBER).unitEn("inch").comparable(true).sortOrder(2).build(),
                        SpecFieldDefinition.builder().key("connectivity").labelEn("Connectivity").groupEn("Network")
                                .dataType(SpecFieldType.MULTI_ENUM).comparable(true).sortOrder(3)
                                .allowedValues(List.of(
                                        SpecOption.builder().value("5g").labelEn("5G").build(),
                                        SpecOption.builder().value("nfc").labelEn("NFC").build()
                                )).build(),
                        SpecFieldDefinition.builder().key("water_resistant").labelEn("Water Resistant").groupEn("Build")
                                .dataType(SpecFieldType.BOOLEAN).comparable(true).sortOrder(4).build(),
                        SpecFieldDefinition.builder().key("internal_note").labelEn("Internal Note").groupEn("Misc")
                                .dataType(SpecFieldType.TEXT).comparable(false).sortOrder(5).build()
                ))
                .build();

        ProductDocument samsungDoc = buildProduct(
                "p2", "samsung-s26", "cat-phones", "b-samsung", "tpl-phones", ProductStatus.PUBLISHED,
                Map.of(
                        "storage_gb", 256,
                        "screen_size", new BigDecimal("6.9"),
                        "connectivity", List.of("5g", "nfc"),
                        "water_resistant", true,
                        "internal_note", "hidden-from-compare"
                )
        );
        ProductDocument appleDoc = buildProduct(
                "p1", "apple-iphone-16", "cat-phones", "b-apple", "tpl-phones", ProductStatus.PUBLISHED,
                Map.of(
                        "storage_gb", new BigDecimal("256.0"),
                        "screen_size", new BigDecimal("6.3"),
                        "connectivity", List.of("nfc", "5g"),
                        "water_resistant", false
                )
        );

        when(productRepository.findBySlugIn(List.of("apple-iphone-16", "samsung-s26")))
                .thenReturn(List.of(appleDoc, samsungDoc));
        when(categoryRepository.findAll()).thenReturn(List.of(root, leaf));
        when(brandRepository.findAllById(any())).thenReturn(List.of(apple, samsung));
        when(specTemplateRepository.findAllById(any())).thenReturn(List.of(tpl));

        // Request samsung first — caller order must be preserved even though cache key is sorted.
        ProductComparisonDto result = service.compareProducts("samsung-s26, apple-iphone-16", "en");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(cacheService).getOrLoad(keyCaptor.capture(), any(TypeReference.class), any());
        assertThat(keyCaptor.getValue()).isEqualTo("compare:en:apple-iphone-16,samsung-s26");

        assertThat(result.categoryMismatchWarning()).isFalse();
        assertThat(result.droppedSlugs()).isEmpty();
        assertThat(result.products()).extracting(ProductComparisonDto.ComparedProductDto::slug)
                .containsExactly("samsung-s26", "apple-iphone-16");
        assertThat(result.products().get(0).warrantySummary()).isEqualTo("24 Months Official");
        assertThat(result.products().get(0).variantOptionsSummary()).containsEntry("Color", List.of("Black"));

        // Non-comparable field must be excluded
        var allRows = result.specGroups().stream().flatMap(g -> g.rows().stream()).toList();
        assertThat(allRows).extracting(ProductComparisonDto.ComparisonSpecRowDto::key)
                .containsExactly("storage_gb", "screen_size", "connectivity", "water_resistant");

        var storageRow = allRows.get(0);
        assertThat(storageRow.hasDifference()).isFalse(); // 256 vs 256.0
        assertThat(storageRow.values().get(0).display()).isEqualTo("256 GB");
        assertThat(storageRow.values().get(1).display()).isEqualTo("256 GB");

        var screenRow = allRows.get(1);
        assertThat(screenRow.hasDifference()).isTrue();
        assertThat(screenRow.values().get(0).display()).isEqualTo("6.9 inch"); // samsung first
        assertThat(screenRow.values().get(1).display()).isEqualTo("6.3 inch"); // apple second

        var connRow = allRows.get(2);
        assertThat(connRow.hasDifference()).isFalse(); // order-independent MULTI_ENUM

        var waterRow = allRows.get(3);
        assertThat(waterRow.hasDifference()).isTrue();
        assertThat(waterRow.values().get(0).display()).isEqualTo("Yes");
        assertThat(waterRow.values().get(1).display()).isEqualTo("No");
    }

    @Test
    void handlesCrossTemplateWarningRedirectsAndDroppedUnpublishedProducts() {
        CategoryDocument activeRoot = CategoryDocument.builder().id("cat-root").slug("electronics").nameEn("Electronics").active(true).build();
        CategoryDocument activePhones = CategoryDocument.builder().id("cat-phones").slug("phones").nameEn("Phones")
                .ancestors(List.of("cat-root")).active(true).build();
        CategoryDocument activeTvs = CategoryDocument.builder().id("cat-tvs").slug("tvs").nameEn("TVs")
                .ancestors(List.of("cat-root")).active(true).build();
        CategoryDocument inactiveRoot = CategoryDocument.builder().id("cat-dead").slug("old").nameEn("Old").active(false).build();
        CategoryDocument childOfInactive = CategoryDocument.builder().id("cat-sub-dead").slug("sub-old").nameEn("Sub Old")
                .ancestors(List.of("cat-dead")).active(true).build();

        BrandDocument brand = BrandDocument.builder().id("b1").slug("lg").nameEn("LG").active(true).build();

        SpecTemplateDocument phoneTpl = SpecTemplateDocument.builder().id("tpl-phones")
                .fields(List.of(SpecFieldDefinition.builder().key("battery_mah").labelEn("Battery").groupEn("Power")
                        .dataType(SpecFieldType.NUMBER).unitEn("mAh").comparable(true).sortOrder(1).build()))
                .build();
        SpecTemplateDocument tvTpl = SpecTemplateDocument.builder().id("tpl-tvs")
                .fields(List.of(SpecFieldDefinition.builder().key("panel_type").labelEn("Panel").groupEn("Display")
                        .dataType(SpecFieldType.TEXT).comparable(true).sortOrder(1).build()))
                .build();

        ProductDocument phoneDoc = buildProduct("p1", "new-phone-slug", "cat-phones", "b1", "tpl-phones",
                ProductStatus.PUBLISHED, Map.of("battery_mah", 5000));
        ProductDocument tvDoc = buildProduct("p2", "lg-oled-c4", "cat-tvs", "b1", "tpl-tvs",
                ProductStatus.PUBLISHED, Map.of("panel_type", "OLED"));
        ProductDocument draftDoc = buildProduct("p3", "draft-item", "cat-phones", "b1", "tpl-phones",
                ProductStatus.DRAFT, Map.of());
        ProductDocument inactiveAncDoc = buildProduct("p4", "hidden-cat-item", "cat-sub-dead", "b1", "tpl-phones",
                ProductStatus.PUBLISHED, Map.of());

        when(productRepository.findBySlugIn(any()))
                .thenReturn(List.of(tvDoc, draftDoc, inactiveAncDoc));
        when(productRepository.findByPreviousSlugsContaining("old-phone-slug"))
                .thenReturn(Optional.of(phoneDoc));
        when(categoryRepository.findAll()).thenReturn(List.of(activeRoot, activePhones, activeTvs, inactiveRoot, childOfInactive));
        when(brandRepository.findAllById(any())).thenReturn(List.of(brand));
        when(specTemplateRepository.findAllById(any())).thenReturn(List.of(phoneTpl, tvTpl));

        ProductComparisonDto result = service.compareProducts("old-phone-slug,lg-oled-c4,draft-item,hidden-cat-item", "en");

        assertThat(result.categoryMismatchWarning()).isTrue();
        assertThat(result.resolvedRedirects()).containsEntry("old-phone-slug", "new-phone-slug");
        assertThat(result.droppedSlugs()).containsExactlyInAnyOrder("draft-item", "hidden-cat-item");
        assertThat(result.products()).extracting(ProductComparisonDto.ComparedProductDto::slug)
                .containsExactly("new-phone-slug", "lg-oled-c4");

        var rowsByKey = result.specGroups().stream()
                .flatMap(g -> g.rows().stream())
                .collect(java.util.stream.Collectors.toMap(
                        ProductComparisonDto.ComparisonSpecRowDto::key,
                        r -> r
                ));
        assertThat(rowsByKey).containsOnlyKeys("battery_mah", "panel_type");
        assertThat(rowsByKey.get("battery_mah").values().get(0).missing()).isFalse(); // new-phone-slug
        assertThat(rowsByKey.get("battery_mah").values().get(1).missing()).isTrue();  // lg-oled-c4
        assertThat(rowsByKey.get("battery_mah").values().get(1).display()).isEqualTo("—");
        assertThat(rowsByKey.get("panel_type").values().get(0).missing()).isTrue();   // new-phone-slug
        assertThat(rowsByKey.get("panel_type").values().get(0).display()).isEqualTo("—");
        assertThat(rowsByKey.get("panel_type").values().get(1).missing()).isFalse();  // lg-oled-c4
    }

    @Test
    void rejectsEmptyTooManyOrInvalidSlugsWithBadRequest() {
        assertThatThrownBy(() -> service.compareProducts("   ", "en"))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", "INVALID_COMPARE_SLUGS");

        assertThatThrownBy(() -> service.compareProducts("a,b,c,d,e", "en"))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", "INVALID_COMPARE_SLUGS");

        assertThatThrownBy(() -> service.compareProducts("bad$slug", "en"))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", "INVALID_COMPARE_SLUGS");

        String oversized = "a".repeat(ProductComparisonService.MAX_RAW_SLUGS_LENGTH + 1);
        assertThatThrownBy(() -> service.compareProducts(oversized, "en"))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", "INVALID_COMPARE_SLUGS");
    }

    @Test
    void doesNotCacheEmptyComparisonResultsWhenAllSlugsAreMissing() {
        when(productRepository.findBySlugIn(List.of("ghost-one", "ghost-two")))
                .thenReturn(List.of());
        when(productRepository.findByPreviousSlugsContaining("ghost-one"))
                .thenReturn(Optional.empty());
        when(productRepository.findByPreviousSlugsContaining("ghost-two"))
                .thenReturn(Optional.empty());

        Object[] loaderResultHolder = new Object[1];
        when(cacheService.getOrLoad(anyString(), any(TypeReference.class), any()))
                .thenAnswer(inv -> {
                    Object loaded = ((Supplier<?>) inv.getArgument(2)).get();
                    loaderResultHolder[0] = loaded;
                    return loaded;
                });

        ProductComparisonDto result = service.compareProducts("ghost-one,ghost-two", "en");

        assertThat(loaderResultHolder[0]).isNull();
        assertThat(result.products()).isEmpty();
        assertThat(result.droppedSlugs()).containsExactlyInAnyOrder("ghost-one", "ghost-two");
    }

    private ProductDocument buildProduct(
            String id,
            String slug,
            String categoryId,
            String brandId,
            String templateId,
            ProductStatus status,
            Map<String, Object> specs
    ) {
        return ProductDocument.builder()
                .id(id)
                .slug(slug)
                .nameEn("Product " + slug)
                .nameAr("منتج " + slug)
                .categoryId(categoryId)
                .brandId(brandId)
                .specTemplateId(templateId)
                .modelNumber("MOD-" + id.toUpperCase())
                .status(status)
                .minPrice(new BigDecimal("19999.00"))
                .maxPrice(new BigDecimal("21999.00"))
                .inStock(true)
                .gallery(List.of(ProductMediaItem.builder().objectKey("products/" + slug + ".png").primary(true).build()))
                .variants(List.of(ProductVariant.builder()
                        .id("v1")
                        .sku("SKU-" + id)
                        .price(new BigDecimal("19999.00"))
                        .compareAtPrice(new BigDecimal("24999.00"))
                        .stockQuantity(5)
                        .active(true)
                        .defaultVariant(true)
                        .options(List.of(VariantOption.builder().nameEn("Color").nameAr("اللون").valueEn("Black").valueAr("أسود").build()))
                        .build()))
                .warranty(ProductWarranty.builder().durationMonths(24).type(WarrantyType.MANUFACTURER).build())
                .ratingSummary(RatingSummary.builder()
                        .averageRating(new BigDecimal("4.70"))
                        .reviewCount(8)
                        .verifiedReviewCount(5)
                        .star5(6)
                        .star4(2)
                        .build())
                .specs(specs)
                .build();
    }
}
