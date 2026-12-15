package com.zyntro.api.product.seed;

import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.catalog.seed.CatalogDataInitializer;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.review.domain.ProductReview;
import com.zyntro.api.review.repository.ProductReviewRepository;
import com.zyntro.api.review.sync.ProductRatingSyncService;
import com.zyntro.api.user.repository.UserRepository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductDataInitializerTest {

    @SuppressWarnings("unchecked")
    @Test
    void catalogDataInitializerUpgradesExistingTemplatesPreservingIdAndBumpingSchemaVersion() {
        SpecTemplateRepository templateRepo = mock(SpecTemplateRepository.class);
        CategoryRepository categoryRepo = mock(CategoryRepository.class);
        BrandRepository brandRepo = mock(BrandRepository.class);

        SpecTemplateDocument oldPhoneTemplate = SpecTemplateDocument.builder()
                .id("existing-phone-tmpl-id")
                .slug("smartphone-specs")
                .schemaVersion(1)
                .fields(List.of(SpecFieldDefinition.builder().key("ram_gb").dataType(SpecFieldType.NUMBER).build()))
                .build();

        when(templateRepo.count()).thenReturn(1L);
        when(templateRepo.findAll()).thenReturn(List.of(oldPhoneTemplate));
        when(categoryRepo.count()).thenReturn(1L);
        when(brandRepo.count()).thenReturn(1L);

        CatalogDataInitializer init = new CatalogDataInitializer(templateRepo, categoryRepo, brandRepo);
        init.run(null);

        ArgumentCaptor<List<SpecTemplateDocument>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(templateRepo).saveAll(savedCaptor.capture());

        List<SpecTemplateDocument> saved = savedCaptor.getValue();
        SpecTemplateDocument upgradedPhone = saved.stream()
                .filter(t -> "smartphone-specs".equals(t.getSlug()))
                .findFirst()
                .orElseThrow();
        assertEquals("existing-phone-tmpl-id", upgradedPhone.getId());
        assertEquals(2, upgradedPhone.getSchemaVersion());
        assertEquals(23, upgradedPhone.getFields().size());
        assertEquals(8, saved.size());
    }

    @SuppressWarnings("unchecked")
    @Test
    void productSeedV2UpgradeResolvesRealMediaDeletesObsoletePreservesIdAndSyncsReviews(@TempDir Path tempSeedMedia) throws Exception {
        SpecTemplateRepository templateRepo = mock(SpecTemplateRepository.class);
        CategoryRepository categoryRepo = mock(CategoryRepository.class);
        BrandRepository brandRepo = mock(BrandRepository.class);
        when(templateRepo.count()).thenReturn(0L);
        when(categoryRepo.count()).thenReturn(0L);
        when(brandRepo.count()).thenReturn(0L);

        CatalogDataInitializer catalogInit = new CatalogDataInitializer(templateRepo, categoryRepo, brandRepo);
        catalogInit.run(null);

        ArgumentCaptor<List<SpecTemplateDocument>> tmplCap = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<CategoryDocument>> catCap = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<BrandDocument>> brandCap = ArgumentCaptor.forClass(List.class);
        verify(templateRepo).saveAll(tmplCap.capture());
        verify(categoryRepo).saveAll(catCap.capture());
        verify(brandRepo).saveAll(brandCap.capture());

        // Stage real JPEG (-1.jpg only) for samsung-galaxy-s26-ultra and real PNG (-1.png & -2.png) for iphone-16-pro-max
        Path phonesMediaDir = tempSeedMedia.resolve("phones");
        Files.createDirectories(phonesMediaDir);
        byte[] fakeJpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 'J', 'F', 'I', 'F'};
        byte[] fakePng = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        Files.write(phonesMediaDir.resolve("samsung-galaxy-s26-ultra-1.jpg"), fakeJpeg);
        Files.write(phonesMediaDir.resolve("iphone-16-pro-max-1.png"), fakePng);
        Files.write(phonesMediaDir.resolve("iphone-16-pro-max-2.png"), fakePng);

        ProductRepository productRepo = mock(ProductRepository.class);
        MediaStorageService mediaStorage = mock(MediaStorageService.class);
        ProductReviewRepository reviewRepo = mock(ProductReviewRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        ProductRatingSyncService ratingSync = mock(ProductRatingSyncService.class);
        CatalogCacheService cacheService = mock(CatalogCacheService.class);
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);

        when(categoryRepo.findAll()).thenReturn(catCap.getValue());
        when(brandRepo.findAll()).thenReturn(brandCap.getValue());
        when(templateRepo.findAll()).thenReturn(tmplCap.getValue());

        UUID existingIphoneId = UUID.randomUUID();
        ProductDocument existingIphone = ProductDocument.builder()
                .id(existingIphoneId.toString())
                .slug("iphone-16-pro-max")
                .version(4L)
                .build();
        ProductDocument obsoleteS23Fe = ProductDocument.builder()
                .id(UUID.randomUUID().toString())
                .slug(ProductDataInitializer.OBSOLETE_PRODUCT_SLUG)
                .build();

        when(productRepo.count()).thenReturn(160L);
        when(mongoTemplate.findOne(any(Query.class), eq(Document.class), eq(ProductDataInitializer.SEED_METADATA_COLLECTION)))
                .thenReturn(null);
        when(productRepo.findAll()).thenReturn(List.of(existingIphone, obsoleteS23Fe));
        when(productRepo.findBySlug(ProductDataInitializer.OBSOLETE_PRODUCT_SLUG))
                .thenReturn(Optional.of(obsoleteS23Fe));
        when(mediaStorage.buildPublicUrl(any())).thenAnswer(inv -> "http://localhost:9000/zyntro-media/" + inv.getArgument(0));
        when(mediaStorage.listObjects("products/seed/")).thenReturn(List.of());

        ProductReview r1 = new ProductReview();
        r1.setProductId(existingIphoneId);
        when(reviewRepo.findAll()).thenReturn(List.of(r1));

        ProductDataInitializer initializer = new ProductDataInitializer(
                productRepo, categoryRepo, brandRepo, templateRepo, mediaStorage,
                reviewRepo, userRepo, ratingSync, cacheService, mongoTemplate
        );

        initializer.runSeedOrUpgrade(true, tempSeedMedia);

        verify(productRepo).delete(obsoleteS23Fe);

        ArgumentCaptor<List<ProductDocument>> savedProductsCap = ArgumentCaptor.forClass(List.class);
        verify(productRepo).saveAll(savedProductsCap.capture());
        List<ProductDocument> savedDocs = savedProductsCap.getValue();
        assertEquals(160, savedDocs.size());

        ProductDocument upgradedIphone = savedDocs.stream()
                .filter(d -> "iphone-16-pro-max".equals(d.getSlug()))
                .findFirst()
                .orElseThrow();
        assertEquals(existingIphoneId.toString(), upgradedIphone.getId());
        assertEquals(4L, upgradedIphone.getVersion());
        assertEquals(2, upgradedIphone.getGallery().size());
        assertEquals("products/seed/phones/iphone-16-pro-max-1.png", upgradedIphone.getGallery().get(0).getObjectKey());

        ProductDocument s26Ultra = savedDocs.stream()
                .filter(d -> "samsung-galaxy-s26-ultra".equals(d.getSlug()))
                .findFirst()
                .orElseThrow();
        assertEquals(1, s26Ultra.getGallery().size());
        assertEquals("products/seed/phones/samsung-galaxy-s26-ultra-1.jpg", s26Ultra.getGallery().get(0).getObjectKey());
        assertTrue(s26Ultra.getVariants().stream().allMatch(v ->
                List.of("products/seed/phones/samsung-galaxy-s26-ultra-1.jpg").equals(v.getImageKeys())));

        verify(mediaStorage).putSeedObject("products/seed/phones/samsung-galaxy-s26-ultra-1.jpg", fakeJpeg, "image/jpeg");
        verify(mediaStorage).putSeedObject("products/seed/phones/iphone-16-pro-max-1.png", fakePng, "image/png");
        verify(ratingSync).syncProductRating(existingIphoneId);
        verify(mongoTemplate).upsert(any(Query.class), any(Update.class), eq(ProductDataInitializer.SEED_METADATA_COLLECTION));
        verify(cacheService).evictAll();
    }

    @Test
    void skipsSeedWhenAlreadyAtVersion2() {
        ProductRepository productRepo = mock(ProductRepository.class);
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        when(productRepo.count()).thenReturn(160L);
        when(mongoTemplate.findOne(any(Query.class), eq(Document.class), eq(ProductDataInitializer.SEED_METADATA_COLLECTION)))
                .thenReturn(new Document("_id", ProductDataInitializer.SEED_METADATA_ID).append("version", 2));

        ProductDataInitializer initializer = new ProductDataInitializer(
                productRepo,
                mock(CategoryRepository.class),
                mock(BrandRepository.class),
                mock(SpecTemplateRepository.class),
                mock(MediaStorageService.class),
                mock(ProductReviewRepository.class),
                mock(UserRepository.class),
                mock(ProductRatingSyncService.class),
                mock(CatalogCacheService.class),
                mongoTemplate
        );

        initializer.runSeedOrUpgrade(true, null);

        verify(productRepo, never()).saveAll(any());
    }
}
