package com.zyntro.api.product.seed;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.SpecValidationResultDto;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.catalog.seed.CatalogDataInitializer;
import com.zyntro.api.catalog.service.SpecValidationService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.VariantOption;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Verifies all 160 seeded products match Phase 4 spec templates, pricing/variant/warranty diversity, and Western numerals. */
class SeedCatalogSpecComplianceTest {

    private static final Pattern EASTERN_ARABIC_DIGITS = Pattern.compile("[\\u0660-\\u0669]");

    @SuppressWarnings("unchecked")
    @Test
    void all160SeededProductsPassSpecTemplatesAndEnforceRules() {
        SpecTemplateRepository templateRepo = mock(SpecTemplateRepository.class);
        CategoryRepository categoryRepo = mock(CategoryRepository.class);
        BrandRepository brandRepo = mock(BrandRepository.class);

        when(templateRepo.count()).thenReturn(0L);
        when(categoryRepo.count()).thenReturn(0L);
        when(brandRepo.count()).thenReturn(0L);

        CatalogDataInitializer catalogInit = new CatalogDataInitializer(templateRepo, categoryRepo, brandRepo);
        catalogInit.run(null);

        ArgumentCaptor<List<SpecTemplateDocument>> tmplCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<CategoryDocument>> catCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<BrandDocument>> brandCaptor = ArgumentCaptor.forClass(List.class);

        verify(templateRepo).saveAll(tmplCaptor.capture());
        verify(categoryRepo).saveAll(catCaptor.capture());
        verify(brandRepo).saveAll(brandCaptor.capture());

        Map<String, CategoryDocument> catsBySlug = new HashMap<>();
        Map<String, CategoryDocument> catsById = new HashMap<>();
        catCaptor.getValue().forEach(c -> {
            catsBySlug.put(c.getSlug(), c);
            catsById.put(c.getId(), c);
        });

        Map<String, BrandDocument> brandsBySlug = new HashMap<>();
        brandCaptor.getValue().forEach(b -> brandsBySlug.put(b.getSlug(), b));

        Map<String, SpecTemplateDocument> templatesBySlug = new HashMap<>();
        Map<String, SpecTemplateDocument> templatesById = new HashMap<>();
        tmplCaptor.getValue().forEach(t -> {
            templatesBySlug.put(t.getSlug(), t);
            templatesById.put(t.getId(), t);
        });

        List<ProductSeedCatalog.SeedProductEntry> entries = ProductSeedCatalog.buildAll160(
                catsBySlug,
                brandsBySlug,
                templatesBySlug,
                key -> "http://localhost:9000/zyntro-media/" + key,
                Instant.now()
        );

        assertEquals(160, entries.size());

        Map<String, Integer> countByTrack = new HashMap<>();
        Set<String> slugs = new HashSet<>();
        Set<String> skus = new HashSet<>();
        SpecValidationService validator = new SpecValidationService();

        int singleSkuProducts = 0;
        int multiVariantProducts = 0;
        int discountedProducts = 0;
        int withWarranty = 0;
        int withoutWarranty = 0;
        int outOfStockVariants = 0;

        for (ProductSeedCatalog.SeedProductEntry entry : entries) {
            countByTrack.merge(entry.track(), 1, Integer::sum);
            ProductDocument p = entry.product();

            assertTrue(slugs.add(p.getSlug()), "Duplicate slug: " + p.getSlug());
            assertFalse("samsung-galaxy-s23-fe-5g".equals(p.getSlug()), "Obsolete S23 FE slug should be replaced");
            assertNotNull(p.getGallery());
            assertEquals(2, p.getGallery().size(), "Expected 2 gallery images for " + p.getSlug());
            assertFalse(p.getVariants().isEmpty(), "Expected >= 1 variant for " + p.getSlug());
            assertNotNull(p.getKeyFeatures());
            assertTrue(p.getKeyFeatures().size() >= 3, "Expected >= 3 keyFeature groups for " + p.getSlug());

            assertNoEasternArabicDigits(p.getNameEn(), p.getNameAr(), p.getShortDescriptionEn(), p.getShortDescriptionAr(),
                    p.getDescriptionEn(), p.getDescriptionAr());
            for (ProductKeyFeatureGroup kfGroup : p.getKeyFeatures()) {
                assertFalse(kfGroup.getTitleEn() == null || kfGroup.getTitleEn().isBlank());
                assertFalse(kfGroup.getTitleAr() == null || kfGroup.getTitleAr().isBlank());
                assertFalse(kfGroup.getBulletsEn().isEmpty());
                assertFalse(kfGroup.getBulletsAr().isEmpty());
                assertNoEasternArabicDigits(kfGroup.getTitleAr());
                kfGroup.getBulletsAr().forEach(this::assertNoEasternArabicDigits);
            }

            if (p.getVariants().size() == 1) {
                singleSkuProducts++;
            } else {
                multiVariantProducts++;
            }
            if (p.isHasDiscount()) {
                discountedProducts++;
            }
            if (p.getWarranty() != null) {
                withWarranty++;
                assertNoEasternArabicDigits(p.getWarranty().getProviderAr(), p.getWarranty().getNotesAr());
            } else {
                withoutWarranty++;
            }

            for (ProductVariant v : p.getVariants()) {
                assertTrue(skus.add(v.getSku()), "Duplicate SKU: " + v.getSku());
                assertEquals(v.getSku().toUpperCase(), v.getSku());
                assertTrue(v.getPrice().compareTo(BigDecimal.ZERO) > 0);
                if (v.getCompareAtPrice() != null) {
                    assertTrue(v.getCompareAtPrice().compareTo(v.getPrice()) > 0);
                }
                if (v.getStockQuantity() == 0) {
                    outOfStockVariants++;
                }
                assertNoEasternArabicDigits(v.getLabelAr());
                if (v.getOptions() != null) {
                    for (VariantOption opt : v.getOptions()) {
                        assertNoEasternArabicDigits(opt.getNameAr(), opt.getValueAr());
                    }
                }
            }

            SpecTemplateDocument tmpl = templatesById.get(p.getSpecTemplateId());
            assertNotNull(tmpl, "Missing spec template on " + p.getSlug());
            CategoryDocument cat = catsById.get(p.getCategoryId());
            SpecValidationResultDto validation = validator.validateSpecs(
                    tmpl, cat.getSlug(), null, p.getSpecs(), true, true
            );
            assertTrue(validation.valid(), "Spec mismatch on " + p.getSlug() + ": " + validation.fieldErrors());
        }

        assertEquals(8, countByTrack.size());
        countByTrack.forEach((track, count) -> assertEquals(20, count, "Expected 20 products in track " + track));
        assertTrue(singleSkuProducts > 20, "Expected substantial single-SKU products");
        assertTrue(multiVariantProducts > 20, "Expected substantial multi-variant products");
        assertTrue(discountedProducts > 20, "Expected substantial discounted products");
        assertTrue(withWarranty > 20, "Expected products with warranties");
        assertTrue(withoutWarranty > 10, "Expected products without warranties");
        assertTrue(outOfStockVariants > 5, "Expected some out-of-stock variants");

        ProductDocument s26Ultra = entries.stream()
                .map(ProductSeedCatalog.SeedProductEntry::product)
                .filter(p -> "samsung-galaxy-s26-ultra".equals(p.getSlug()))
                .findFirst()
                .orElseThrow();
        assertEquals("SM-S948B", s26Ultra.getModelNumber());
        assertEquals(23, s26Ultra.getSpecs().size());
        assertEquals(7, s26Ultra.getKeyFeatures().size());
        ProductVariant s26Default = s26Ultra.getVariants().stream()
                .filter(ProductVariant::isDefaultVariant)
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("84399.00"), s26Default.getPrice());
        assertEquals(new BigDecimal("85999.00"), s26Default.getCompareAtPrice());
        assertTrue(s26Ultra.getVariants().stream().anyMatch(v ->
                v.getStockQuantity() == 0 && new BigDecimal("104999.00").equals(v.getPrice())));

        ProductDocument iphone16ProMax = entries.stream()
                .map(ProductSeedCatalog.SeedProductEntry::product)
                .filter(p -> "iphone-16-pro-max".equals(p.getSlug()))
                .findFirst()
                .orElseThrow();
        assertFalse(iphone16ProMax.getVariants().get(0).getOptions().stream()
                .anyMatch(o -> "RAM Size".equals(o.getNameEn())));

        byte[] samplePng = SeedProductImageGenerator.generateProductPng(
                "phones", "Apple", "iPhone 16 Pro Max", "6.9\" · 120 Hz · 5G", 1, 0
        );
        assertTrue(samplePng.length > 500);
        assertEquals((byte) 0x89, samplePng[0]);
        assertEquals((byte) 'P', samplePng[1]);
    }

    private void assertNoEasternArabicDigits(String... values) {
        for (String val : values) {
            if (val != null) {
                assertFalse(EASTERN_ARABIC_DIGITS.matcher(val).find(),
                        "Found Eastern Arabic numerals in: " + val);
            }
        }
    }
}
