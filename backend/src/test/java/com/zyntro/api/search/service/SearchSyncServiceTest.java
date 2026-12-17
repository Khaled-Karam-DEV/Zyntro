package com.zyntro.api.search.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.notification.config.NotificationProperties;
import com.zyntro.api.notification.retry.ExponentialBackoffRetryExecutor;
import com.zyntro.api.notification.retry.RetryExecutor;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.service.ProductDeletedEvent;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.dto.AdminReindexResultDto;
import com.zyntro.api.search.dto.AdminSearchStatusDto;
import com.zyntro.api.search.seed.SearchBootstrapInitializer;
import com.zyntro.api.search.sync.CatalogSearchSyncListener;
import com.zyntro.api.search.sync.SearchSyncEvents.BrandSearchSyncEvent;
import com.zyntro.api.search.sync.SearchSyncEvents.ProductSearchSyncEvent;
import com.zyntro.api.search.typesense.TypesenseClient;
import com.zyntro.api.search.typesense.TypesenseException;
import com.zyntro.api.search.typesense.TypesenseModels.CollectionInfo;
import com.zyntro.api.search.typesense.TypesenseModels.ImportSummary;
import com.zyntro.api.search.util.SearchSynonyms;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SearchSyncServiceTest {

    private TypesenseClient typesenseClient;
    private ProductRepository productRepository;
    private CategoryRepository categoryRepository;
    private BrandRepository brandRepository;
    private SpecTemplateRepository specTemplateRepository;
    private MongoTemplate mongoTemplate;
    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOps;
    private SearchSyncService syncService;

    private CategoryDocument phones;
    private BrandDocument apple;
    private ProductDocument iphone;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        typesenseClient = mock(TypesenseClient.class);
        productRepository = mock(ProductRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        brandRepository = mock(BrandRepository.class);
        specTemplateRepository = mock(SpecTemplateRepository.class);
        mongoTemplate = mock(MongoTemplate.class);
        redisTemplate = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        MediaStorageService mediaStorage = mock(MediaStorageService.class);
        ProductIndexMapper mapper = new ProductIndexMapper(mediaStorage);
        SearchProperties props = new SearchProperties(
                true, "http://localhost:8108", "dev_key", "zyntro_products", 1000, 2000, true, null
        );
        RetryExecutor retryExecutor = new ExponentialBackoffRetryExecutor(
                new NotificationProperties(null, null, new NotificationProperties.Retry(2, 1, 1.0), null),
                ms -> {}
        );

        syncService = new SearchSyncService(
                props, typesenseClient, mapper, productRepository, categoryRepository,
                brandRepository, specTemplateRepository, mongoTemplate, retryExecutor, redisTemplate
        );

        phones = CategoryDocument.builder()
                .id("c-phones").slug("phones").nameEn("Smartphones").nameAr("الهواتف")
                .ancestors(List.of()).active(true).build();
        apple = BrandDocument.builder()
                .id("b-apple").slug("apple").nameEn("Apple").nameAr("أبل").active(true).build();
        iphone = ProductDocument.builder()
                .id(UUID.randomUUID().toString()).slug("iphone-16-pro").categoryId("c-phones").brandId("b-apple")
                .nameEn("iPhone 16 Pro").nameAr("آيفون 16 برو").status(ProductStatus.PUBLISHED)
                .variants(List.of(ProductVariant.builder().id("v1").sku("IPH16").price(BigDecimal.TEN).active(true).build()))
                .minPrice(BigDecimal.TEN).maxPrice(BigDecimal.TEN).createdAt(Instant.now()).build();

        when(categoryRepository.findAll()).thenReturn(List.of(phones));
        when(brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc()).thenReturn(List.of(apple));
        when(specTemplateRepository.findAll()).thenReturn(List.of(
                SpecTemplateDocument.builder().id("t1").slug("s").active(true).fields(List.of()).build()
        ));
    }

    @Test
    void fullReindexCreatesVersionedCollectionImportsSeedsSynonymsSwapsAliasAndCleansStaleCollections() {
        when(valueOps.setIfAbsent(eq(SearchSyncService.REINDEX_LOCK_KEY), anyString(), any(Duration.class)))
                .thenReturn(true);
        when(typesenseClient.isHealthy()).thenReturn(true);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of(iphone));
        when(typesenseClient.importDocumentsJsonl(anyString(), anyList())).thenReturn(new ImportSummary(1L, 0L));
        when(typesenseClient.listCollections()).thenAnswer(inv -> List.of(
                new CollectionInfo("zyntro_products_v1000", 1),
                new CollectionInfo("unrelated_collection", 5)
        ));

        AdminReindexResultDto result = syncService.fullReindex();
        assertTrue(result.collectionName().startsWith("zyntro_products_v"));
        assertEquals(1L, result.indexedDocuments());
        assertEquals(0L, result.failedDocuments());
        assertEquals(SearchSynonyms.all().size(), result.synonymsSeeded());

        verify(typesenseClient).createCollection(any());
        verify(typesenseClient, times(SearchSynonyms.all().size())).upsertSynonym(eq(result.collectionName()), anyString(), anyList());
        verify(typesenseClient).upsertAlias("zyntro_products", result.collectionName());
        verify(typesenseClient).deleteCollectionQuietly("zyntro_products_v1000");
        verify(typesenseClient, never()).deleteCollectionQuietly("unrelated_collection");
    }

    @Test
    void fullReindexRejectsConcurrentRunWith409AndUnavailableWith503() {
        when(valueOps.setIfAbsent(eq(SearchSyncService.REINDEX_LOCK_KEY), anyString(), any(Duration.class)))
                .thenReturn(false);
        AppException conflict = assertThrows(AppException.class, () -> syncService.fullReindex());
        assertEquals(HttpStatus.CONFLICT, conflict.getStatus());
        assertEquals("REINDEX_IN_PROGRESS", conflict.getErrorCode());

        when(valueOps.setIfAbsent(eq(SearchSyncService.REINDEX_LOCK_KEY), anyString(), any(Duration.class)))
                .thenReturn(true);
        when(typesenseClient.isHealthy()).thenReturn(false);
        AppException unavailable = assertThrows(AppException.class, () -> syncService.fullReindex());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatus());
    }

    @Test
    void statusAndBootstrapAndResilientEventListenerWorkWithoutFailingPrimaryWrites() {
        when(typesenseClient.isHealthy()).thenReturn(true);
        when(typesenseClient.getAliasCollection("zyntro_products")).thenReturn(Optional.of("zyntro_products_v999"));
        when(typesenseClient.getCollection("zyntro_products_v999")).thenReturn(Optional.of(new CollectionInfo("zyntro_products_v999", 1L)));
        when(typesenseClient.countSynonyms("zyntro_products_v999")).thenReturn(28);
        when(mongoTemplate.count(any(Query.class), eq(ProductDocument.class))).thenReturn(1L);

        AdminSearchStatusDto status = syncService.getStatus();
        assertTrue(status.enabled());
        assertTrue(status.healthy());
        assertTrue(status.inSync());
        assertEquals(1L, status.indexedDocuments());
        assertEquals(28L, status.synonymCount());

        // Bootstrap triggers reindex when alias missing and MongoDB has visible products
        when(typesenseClient.getAliasCollection("zyntro_products")).thenReturn(Optional.empty());
        when(valueOps.setIfAbsent(eq(SearchSyncService.REINDEX_LOCK_KEY), anyString(), any(Duration.class))).thenReturn(true);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of(iphone));
        when(typesenseClient.importDocumentsJsonl(anyString(), anyList())).thenReturn(new ImportSummary(1L, 0L));

        SearchBootstrapInitializer bootstrap = new SearchBootstrapInitializer(syncService);
        bootstrap.run(null);
        verify(typesenseClient, atLeastOnce()).upsertAlias(eq("zyntro_products"), anyString());

        // Live sync listener retries and absorbs Typesense outage without throwing
        when(typesenseClient.getAliasCollection("zyntro_products")).thenReturn(Optional.of("zyntro_products_v999"));
        when(productRepository.findById(iphone.getId())).thenReturn(Optional.of(iphone));
        doThrow(new TypesenseException("Transient blip")).when(typesenseClient).upsertDocument(anyString(), any());

        CatalogSearchSyncListener listener = new CatalogSearchSyncListener(syncService);
        assertDoesNotThrow(() -> listener.onProductSynced(new ProductSearchSyncEvent(iphone.getId())));
        verify(typesenseClient, times(2)).upsertDocument(eq("zyntro_products"), any());

        doThrow(new TypesenseException("Delete blip")).when(typesenseClient).deleteDocument(anyString(), anyString());
        assertDoesNotThrow(() -> listener.onProductDeleted(new ProductDeletedEvent(UUID.fromString(iphone.getId()))));
    }

    @Test
    void fullReindexAbortsAliasSwapAndDeletesNewCollectionOnPartialFailure() {
        when(valueOps.setIfAbsent(eq(SearchSyncService.REINDEX_LOCK_KEY), anyString(), any(Duration.class)))
                .thenReturn(true);
        when(typesenseClient.isHealthy()).thenReturn(true);
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of(iphone));
        when(typesenseClient.importDocumentsJsonl(anyString(), anyList())).thenReturn(new ImportSummary(0L, 1L));

        AppException ex = assertThrows(AppException.class, () -> syncService.fullReindex());
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertEquals("SEARCH_REINDEX_FAILED", ex.getErrorCode());

        verify(typesenseClient, never()).upsertAlias(eq("zyntro_products"), anyString());
        verify(typesenseClient).deleteCollectionQuietly(anyString());
    }

    @Test
    void syncProductBatchRetriesPartialImportFailureAndBatchDeletesHiddenProducts() {
        ProductDocument hiddenDraft = ProductDocument.builder()
                .id("p-hidden").slug("hidden-item").categoryId("c-phones").brandId("b-apple")
                .nameEn("Hidden").nameAr("مخفي").status(ProductStatus.DRAFT)
                .variants(List.of()).minPrice(BigDecimal.TEN).maxPrice(BigDecimal.TEN).build();

        when(typesenseClient.getAliasCollection("zyntro_products")).thenReturn(Optional.of("zyntro_products_v999"));
        when(mongoTemplate.find(any(Query.class), eq(ProductDocument.class))).thenReturn(List.of(iphone, hiddenDraft));
        when(typesenseClient.importDocumentsJsonl(eq("zyntro_products"), anyList()))
                .thenReturn(new ImportSummary(0L, 1L))
                .thenReturn(new ImportSummary(1L, 0L));

        CatalogSearchSyncListener listener = new CatalogSearchSyncListener(syncService);
        assertDoesNotThrow(() -> listener.onBrandChanged(new BrandSearchSyncEvent("b-apple")));

        verify(typesenseClient, times(2)).importDocumentsJsonl(eq("zyntro_products"), anyList());
        verify(typesenseClient).deleteDocumentsByIds("zyntro_products", List.of("p-hidden"));
    }
}
