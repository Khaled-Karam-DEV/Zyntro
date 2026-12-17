package com.zyntro.api.search.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.dto.ProductCardDto;
import com.zyntro.api.search.dto.ProductSuggestDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductIndexMapperTest {

    private MediaStorageService mediaStorageService;
    private ProductIndexMapper mapper;

    @BeforeEach
    void setUp() {
        mediaStorageService = mock(MediaStorageService.class);
        when(mediaStorageService.buildPublicUrl(anyString())).thenAnswer(inv -> "http://localhost:9000/zyntro-media/" + inv.getArgument(0));
        mapper = new ProductIndexMapper(mediaStorageService);
    }

    @Test
    void enforcesVisibilityParityAcrossProductStatusBrandAndAncestorHierarchy() {
        CategoryDocument root = CategoryDocument.builder().id("c1").slug("phones").ancestors(List.of()).active(true).build();
        CategoryDocument leaf = CategoryDocument.builder().id("c2").slug("5g-flagships").ancestors(List.of("c1")).active(true).build();
        BrandDocument apple = BrandDocument.builder().id("b1").slug("apple").active(true).build();
        ProductDocument product = ProductDocument.builder()
                .id("p1").status(ProductStatus.PUBLISHED).categoryId("c2").brandId("b1").build();

        Map<String, CategoryDocument> cats = Map.of("c1", root, "c2", leaf);
        Map<String, BrandDocument> brands = Map.of("b1", apple);

        assertTrue(mapper.isProductVisible(product, cats, brands));

        root.setActive(false);
        assertFalse(mapper.isProductVisible(product, cats, brands));

        root.setActive(true);
        product.setStatus(ProductStatus.DRAFT);
        assertFalse(mapper.isProductVisible(product, cats, brands));

        product.setStatus(ProductStatus.PUBLISHED);
        assertFalse(mapper.isProductVisible(product, cats, Map.of()));
    }

    @Test
    void mapsTypedDynamicSpecFieldsExactPricesAndLocalizedCardDtoWithoutKeyCollision() {
        CategoryDocument phones = CategoryDocument.builder()
                .id("c-phones").slug("phones").nameEn("Smartphones").nameAr("الهواتف الذكية")
                .ancestors(List.of()).active(true).build();
        CategoryDocument leaf = CategoryDocument.builder()
                .id("c-5g").slug("5g-flagships").nameEn("5G Flagships").nameAr("هواتف 5G")
                .ancestors(List.of("c-phones")).active(true).build();
        BrandDocument apple = BrandDocument.builder()
                .id("b-apple").slug("apple").nameEn("Apple").nameAr("أبل").active(true).build();

        SpecTemplateDocument phoneTmpl = SpecTemplateDocument.builder()
                .id("t-phone").slug("smartphone-specs").active(true)
                .fields(List.of(
                        SpecFieldDefinition.builder()
                                .key("display_type").dataType(SpecFieldType.ENUM).filterable(true)
                                .allowedValues(List.of(SpecOption.builder().value("OLED").labelEn("OLED").labelAr("أوليد").build()))
                                .build(),
                        SpecFieldDefinition.builder()
                                .key("ram_gb").dataType(SpecFieldType.NUMBER).unitEn("GB").filterable(true).build(),
                        SpecFieldDefinition.builder()
                                .key("network_5g").dataType(SpecFieldType.BOOLEAN).labelEn("5G support").labelAr("دعم 5G").filterable(true).build(),
                        SpecFieldDefinition.builder()
                                .key("hdr_formats").dataType(SpecFieldType.MULTI_ENUM).filterable(true)
                                .allowedValues(List.of(SpecOption.builder().value("DOLBY_VISION").labelEn("Dolby Vision").labelAr("دولبي فيجن").build()))
                                .build()
                ))
                .build();

        ProductDocument phone = ProductDocument.builder()
                .id("p1").slug("iphone-16-pro").categoryId("c-5g").brandId("b-apple")
                .modelNumber("A3293")
                .nameEn("Apple iPhone 16 Pro").nameAr("أبل آيفون 16 برو")
                .shortDescriptionEn("Titanium 5G").shortDescriptionAr("تيتانيوم 5G")
                .status(ProductStatus.PUBLISHED).featured(true)
                .gallery(List.of(ProductMediaItem.builder().objectKey("products/seed/phones/iphone-16-pro-1.png").primary(true).build()))
                .variants(List.of(ProductVariant.builder()
                        .id("v1").sku("IPH16P-256").price(new BigDecimal("129999.99"))
                        .compareAtPrice(new BigDecimal("139999.99")).stockQuantity(5).active(true).defaultVariant(true).build()))
                .minPrice(new BigDecimal("129999.99")).maxPrice(new BigDecimal("129999.99"))
                .hasDiscount(true).inStock(true)
                .specs(Map.of(
                        "display_type", "OLED",
                        "ram_gb", 8,
                        "network_5g", true,
                        "hdr_formats", List.of("DOLBY_VISION")
                ))
                .ratingSummary(RatingSummary.builder().averageRating(new BigDecimal("4.85")).reviewCount(14).build())
                .createdAt(Instant.parse("2026-01-15T10:00:00Z"))
                .build();

        Map<String, Object> tsDoc = mapper.toTypesenseDocument(
                phone, apple, leaf, Map.of("c-phones", phones, "c-5g", leaf), phoneTmpl
        );

        assertEquals("OLED", tsDoc.get("spec_enum_display_type"));
        assertEquals(8.0, tsDoc.get("spec_num_ram_gb"));
        assertEquals(true, tsDoc.get("spec_bool_network_5g"));
        assertEquals(List.of("DOLBY_VISION"), tsDoc.get("spec_multi_hdr_formats"));
        assertEquals(List.of("phones", "5g-flagships"), tsDoc.get("categoryPathSlugs"));
        assertTrue(String.valueOf(tsDoc.get("nameSearch")).contains("ايفون 16 برو"));

        ProductCardDto cardAr = mapper.toCardDto(tsDoc, true);
        assertEquals("أبل آيفون 16 برو", cardAr.name());
        assertEquals("أبل", cardAr.brandName());
        assertEquals(new BigDecimal("129999.99"), cardAr.minPrice());
        assertEquals(new BigDecimal("139999.99"), cardAr.compareAtPrice());
        assertEquals(7, cardAr.discountPercent());
        assertEquals("http://localhost:9000/zyntro-media/products/seed/phones/iphone-16-pro-1.png", cardAr.primaryImageUrl());

        ProductSuggestDto suggestEn = mapper.toSuggestDto(tsDoc, false);
        assertEquals("Apple iPhone 16 Pro", suggestEn.name());
        assertFalse(suggestEn.name().contains("<mark>"));

        // Laptop TEXT display_type must NOT emit spec_enum_display_type
        SpecTemplateDocument laptopTmpl = SpecTemplateDocument.builder()
                .id("t-laptop").slug("laptop-specs").active(true)
                .fields(List.of(SpecFieldDefinition.builder().key("display_type").dataType(SpecFieldType.TEXT).build()))
                .build();
        ProductDocument laptop = ProductDocument.builder()
                .id("p2").slug("macbook-pro").categoryId("c-5g").brandId("b-apple")
                .nameEn("MacBook Pro").nameAr("ماك بوك برو")
                .variants(List.of())
                .minPrice(new BigDecimal("85000.00")).maxPrice(new BigDecimal("85000.00"))
                .specs(Map.of("display_type", "Liquid Retina XDR"))
                .build();
        Map<String, Object> laptopDoc = mapper.toTypesenseDocument(
                laptop, apple, leaf, Map.of("c-phones", phones, "c-5g", leaf), laptopTmpl
        );
        assertNull(laptopDoc.get("spec_enum_display_type"));
        assertTrue(String.valueOf(laptopDoc.get("specSearch")).contains("liquid retina xdr"));
    }
}
