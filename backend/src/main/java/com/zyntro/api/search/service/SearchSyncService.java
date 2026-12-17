package com.zyntro.api.search.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.notification.retry.RetryExecutor;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.dto.AdminReindexResultDto;
import com.zyntro.api.search.dto.AdminSearchStatusDto;
import com.zyntro.api.search.typesense.TypesenseClient;
import com.zyntro.api.search.typesense.TypesenseException;
import com.zyntro.api.search.typesense.TypesenseModels.CollectionInfo;
import com.zyntro.api.search.typesense.TypesenseModels.ImportSummary;
import com.zyntro.api.search.typesense.TypesenseProductSchema;
import com.zyntro.api.search.util.SearchSynonyms;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/** Handles live Typesense sync, zero-downtime collection alias reindexing, and search index health/status. */
@Slf4j
@Service
public class SearchSyncService {

    static final String REINDEX_LOCK_KEY = "zyntro:lock:search-reindex";
    private static final String LAST_REINDEX_AT_KEY = "zyntro:search:meta:last-reindexed-at";
    private static final String LAST_REINDEX_DURATION_KEY = "zyntro:search:meta:last-duration-ms";
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);
    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end",
            Long.class
    );

    private final SearchProperties searchProperties;
    private final TypesenseClient typesenseClient;
    private final ProductIndexMapper productIndexMapper;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final SpecTemplateRepository specTemplateRepository;
    private final MongoTemplate mongoTemplate;
    private final RetryExecutor retryExecutor;
    private final StringRedisTemplate redisTemplate;

    private final AtomicBoolean reindexInProgress = new AtomicBoolean(false);
    private final AtomicLong lastCollectionTimestamp = new AtomicLong(0L);
    private volatile Instant lastReindexedAt;
    private volatile Long lastReindexDurationMs;

    public SearchSyncService(
            SearchProperties searchProperties,
            TypesenseClient typesenseClient,
            ProductIndexMapper productIndexMapper,
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            SpecTemplateRepository specTemplateRepository,
            MongoTemplate mongoTemplate,
            RetryExecutor retryExecutor
    ) {
        this(
                searchProperties,
                typesenseClient,
                productIndexMapper,
                productRepository,
                categoryRepository,
                brandRepository,
                specTemplateRepository,
                mongoTemplate,
                retryExecutor,
                null
        );
    }

    @Autowired
    public SearchSyncService(
            SearchProperties searchProperties,
            TypesenseClient typesenseClient,
            ProductIndexMapper productIndexMapper,
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            SpecTemplateRepository specTemplateRepository,
            MongoTemplate mongoTemplate,
            RetryExecutor retryExecutor,
            @Autowired(required = false) StringRedisTemplate redisTemplate
    ) {
        this.searchProperties = searchProperties;
        this.typesenseClient = typesenseClient;
        this.productIndexMapper = productIndexMapper;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.specTemplateRepository = specTemplateRepository;
        this.mongoTemplate = mongoTemplate;
        this.retryExecutor = retryExecutor;
        this.redisTemplate = redisTemplate;
    }

    public AdminSearchStatusDto getStatus() {
        boolean enabled = searchProperties.isConfigured();
        boolean healthy = enabled && typesenseClient.isHealthy();
        String aliasName = searchProperties.collectionAlias();
        long mongoVisibleCount = countVisibleMongoProducts();

        String activeCollection = null;
        long indexedDocuments = 0L;
        long synonymCount = 0L;

        if (healthy) {
            try {
                activeCollection = typesenseClient.getAliasCollection(aliasName).orElse(null);
                if (activeCollection != null) {
                    indexedDocuments = typesenseClient.getCollection(activeCollection)
                            .map(CollectionInfo::numDocuments)
                            .orElse(0L);
                    synonymCount = typesenseClient.countSynonyms(activeCollection);
                }
            } catch (RuntimeException ex) {
                log.warn("Failed to inspect Typesense collection status: {}", ex.getMessage());
                healthy = false;
                activeCollection = null;
                indexedDocuments = 0L;
                synonymCount = 0L;
            }
        }

        boolean running = reindexInProgress.get() || isRedisReindexLockHeld();
        boolean inSync = enabled && healthy && activeCollection != null
                && !running && indexedDocuments == mongoVisibleCount;

        return new AdminSearchStatusDto(
                enabled,
                healthy,
                aliasName,
                activeCollection,
                indexedDocuments,
                mongoVisibleCount,
                inSync,
                running,
                resolveLastReindexedAt(),
                resolveLastReindexDurationMs(),
                synonymCount
        );
    }

    public AdminReindexResultDto fullReindex() {
        if (!reindexInProgress.compareAndSet(false, true)) {
            throw new AppException(
                    "REINDEX_IN_PROGRESS",
                    "A catalog search reindex is already in progress.",
                    HttpStatus.CONFLICT
            );
        }

        String lockToken = null;
        try {
            lockToken = acquireRedisReindexLock();
            if (!searchProperties.isConfigured() || !typesenseClient.isHealthy()) {
                throw new AppException(
                        "SEARCH_UNAVAILABLE",
                        "Search engine is disabled or unreachable.",
                        HttpStatus.SERVICE_UNAVAILABLE
                );
            }

            long startNanos = System.nanoTime();
            String aliasName = searchProperties.collectionAlias();
            String collectionName = aliasName + "_v" + nextCollectionTimestamp();

            typesenseClient.createCollection(TypesenseProductSchema.buildCollectionSchema(collectionName));
            boolean aliasSwapped = false;
            try {
                CatalogSnapshot snapshot = loadCatalogSnapshot();
                List<Map<String, Object>> docs = buildVisibleIndexDocuments(snapshot);

                ImportSummary importSummary = typesenseClient.importDocumentsJsonl(collectionName, docs);
                if (!docs.isEmpty() && (importSummary.indexedDocuments() == 0 || importSummary.failedDocuments() > 0)) {
                    throw new AppException(
                            "SEARCH_REINDEX_FAILED",
                            "Typesense reindex aborted for '" + collectionName + "' because "
                                    + importSummary.failedDocuments() + " of " + docs.size()
                                    + " product document(s) failed to index.",
                            HttpStatus.BAD_GATEWAY
                    );
                }

                int synonymsSeeded = 0;
                for (SearchSynonyms.SynonymEntry entry : SearchSynonyms.all()) {
                    typesenseClient.upsertSynonym(collectionName, entry.id(), entry.synonyms());
                    synonymsSeeded++;
                }

                typesenseClient.upsertAlias(aliasName, collectionName);
                aliasSwapped = true;

                deleteStaleVersionedCollections(aliasName, collectionName);

                Instant completedAt = Instant.now();
                long durationMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
                recordReindexMetadata(completedAt, durationMs);

                log.info("Completed Typesense reindex into '{}' (alias '{}'): {} indexed, {} failed, {} synonyms in {} ms.",
                        collectionName, aliasName, importSummary.indexedDocuments(),
                        importSummary.failedDocuments(), synonymsSeeded, durationMs);

                return new AdminReindexResultDto(
                        collectionName,
                        importSummary.indexedDocuments(),
                        importSummary.failedDocuments(),
                        synonymsSeeded,
                        durationMs,
                        completedAt
                );
            } finally {
                if (!aliasSwapped) {
                    typesenseClient.deleteCollectionQuietly(collectionName);
                }
            }
        } finally {
            releaseRedisReindexLock(lockToken);
            reindexInProgress.set(false);
        }
    }

    public void bootstrapIfNeeded() {
        if (!searchProperties.isConfigured() || !typesenseClient.isHealthy()) {
            return;
        }
        String aliasName = searchProperties.collectionAlias();
        Optional<String> activeCollection = typesenseClient.getAliasCollection(aliasName);
        long indexedDocs = activeCollection
                .flatMap(typesenseClient::getCollection)
                .map(CollectionInfo::numDocuments)
                .orElse(0L);
        if (activeCollection.isEmpty() || indexedDocs == 0L) {
            long visibleMongoCount = countVisibleMongoProducts();
            if (visibleMongoCount > 0L) {
                log.info("Typesense alias '{}' is missing or empty while MongoDB has {} visible product(s); starting initial reindex.",
                        aliasName, visibleMongoCount);
                fullReindex();
            }
        }
    }

    public void syncProductById(String productId) {
        if (!searchProperties.isConfigured() || productId == null || productId.isBlank()) {
            return;
        }
        String aliasName = searchProperties.collectionAlias();
        boolean ok = retryExecutor.executeWithRetry("searchSyncProduct:" + productId, () -> {
            if (typesenseClient.getAliasCollection(aliasName).isEmpty()) {
                return;
            }
            Optional<ProductDocument> productOpt = productRepository.findById(productId);
            if (productOpt.isEmpty()) {
                typesenseClient.deleteDocument(aliasName, productId);
                return;
            }
            CatalogSnapshot snapshot = loadCatalogSnapshot();
            ProductDocument product = productOpt.get();
            if (!productIndexMapper.isProductVisible(product, snapshot.categoriesById(), snapshot.activeBrandsById())) {
                typesenseClient.deleteDocument(aliasName, productId);
                return;
            }
            Map<String, Object> doc = mapSingleDocument(product, snapshot);
            if (doc != null) {
                typesenseClient.upsertDocument(aliasName, doc);
            }
        });
        if (!ok) {
            log.warn("Search sync skipped/failed for product '{}' after retries; MongoDB state remains intact.", productId);
        }
    }

    public void deleteProductById(String productId) {
        if (!searchProperties.isConfigured() || productId == null || productId.isBlank()) {
            return;
        }
        String aliasName = searchProperties.collectionAlias();
        boolean ok = retryExecutor.executeWithRetry("searchDeleteProduct:" + productId, () -> {
            if (typesenseClient.getAliasCollection(aliasName).isEmpty()) {
                return;
            }
            typesenseClient.deleteDocument(aliasName, productId);
        });
        if (!ok) {
            log.warn("Search delete skipped/failed for product '{}' after retries.", productId);
        }
    }

    public void syncCategorySubtree(String categoryId) {
        if (!searchProperties.isConfigured() || categoryId == null || categoryId.isBlank()) {
            return;
        }
        Set<String> categoryIds = new LinkedHashSet<>();
        categoryIds.add(categoryId);
        categoryRepository.findAllByAncestorsContaining(categoryId).forEach(c -> categoryIds.add(c.getId()));
        List<ProductDocument> products = mongoTemplate.find(
                Query.query(Criteria.where("categoryId").in(categoryIds)),
                ProductDocument.class
        );
        syncProductBatch("searchSyncCategory:" + categoryId, products);
    }

    public void syncBrand(String brandId) {
        if (!searchProperties.isConfigured() || brandId == null || brandId.isBlank()) {
            return;
        }
        List<ProductDocument> products = mongoTemplate.find(
                Query.query(Criteria.where("brandId").is(brandId)),
                ProductDocument.class
        );
        syncProductBatch("searchSyncBrand:" + brandId, products);
    }

    public void syncSpecTemplate(String templateId) {
        if (!searchProperties.isConfigured() || templateId == null || templateId.isBlank()) {
            return;
        }
        List<CategoryDocument> allCategories = categoryRepository.findAll();
        Set<String> directCatIds = allCategories.stream()
                .filter(c -> templateId.equals(c.getSpecTemplateId()))
                .map(CategoryDocument::getId)
                .collect(Collectors.toSet());
        if (directCatIds.isEmpty()) {
            return;
        }
        Set<String> affectedCatIds = new LinkedHashSet<>(directCatIds);
        for (CategoryDocument cat : allCategories) {
            if (cat.getAncestors() != null && cat.getAncestors().stream().anyMatch(directCatIds::contains)) {
                affectedCatIds.add(cat.getId());
            }
        }
        List<ProductDocument> products = mongoTemplate.find(
                Query.query(Criteria.where("categoryId").in(affectedCatIds)),
                ProductDocument.class
        );
        syncProductBatch("searchSyncTemplate:" + templateId, products);
    }

    private void syncProductBatch(String operationName, List<ProductDocument> products) {
        if (products == null || products.isEmpty()) {
            return;
        }
        String aliasName = searchProperties.collectionAlias();
        boolean ok = retryExecutor.executeWithRetry(operationName, () -> {
            if (typesenseClient.getAliasCollection(aliasName).isEmpty()) {
                return;
            }
            CatalogSnapshot snapshot = loadCatalogSnapshot();
            List<Map<String, Object>> toUpsert = new ArrayList<>();
            List<String> toDeleteIds = new ArrayList<>();

            for (ProductDocument product : products) {
                if (productIndexMapper.isProductVisible(product, snapshot.categoriesById(), snapshot.activeBrandsById())) {
                    Map<String, Object> mapped = mapSingleDocument(product, snapshot);
                    if (mapped != null) {
                        toUpsert.add(mapped);
                    }
                } else if (product.getId() != null) {
                    toDeleteIds.add(product.getId());
                }
            }

            if (!toUpsert.isEmpty()) {
                ImportSummary summary = typesenseClient.importDocumentsJsonl(aliasName, toUpsert);
                if (summary != null && summary.failedDocuments() > 0) {
                    throw new TypesenseException(
                            "Batch import into '" + aliasName + "' had " + summary.failedDocuments() + " failed document(s)."
                    );
                }
            }
            if (!toDeleteIds.isEmpty()) {
                typesenseClient.deleteDocumentsByIds(aliasName, toDeleteIds);
            }
        });
        if (!ok) {
            log.warn("Batch search sync '{}' failed after retries; MongoDB writes were not affected.", operationName);
        }
    }

    public long countVisibleMongoProducts() {
        List<CategoryDocument> allCategories = categoryRepository.findAll();
        Map<String, CategoryDocument> categoriesById = allCategories.stream()
                .collect(Collectors.toMap(CategoryDocument::getId, c -> c));
        Set<String> activeCategoryIds = allCategories.stream()
                .filter(cat -> productIndexMapper.isCategoryHierarchyActive(cat, categoriesById))
                .map(CategoryDocument::getId)
                .collect(Collectors.toSet());
        if (activeCategoryIds.isEmpty()) {
            return 0L;
        }

        Set<String> activeBrandIds = brandRepository
                .findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc().stream()
                .map(BrandDocument::getId)
                .collect(Collectors.toSet());
        if (activeBrandIds.isEmpty()) {
            return 0L;
        }

        Query query = new Query(new Criteria().andOperator(
                Criteria.where("status").is(ProductStatus.PUBLISHED),
                Criteria.where("categoryId").in(activeCategoryIds),
                Criteria.where("brandId").in(activeBrandIds)
        ));
        return mongoTemplate.count(query, ProductDocument.class);
    }

    private CatalogSnapshot loadCatalogSnapshot() {
        List<CategoryDocument> allCategories = categoryRepository.findAll();
        Map<String, CategoryDocument> categoriesById = allCategories.stream()
                .collect(Collectors.toMap(CategoryDocument::getId, c -> c));
        Set<String> activeCategoryIds = allCategories.stream()
                .filter(cat -> productIndexMapper.isCategoryHierarchyActive(cat, categoriesById))
                .map(CategoryDocument::getId)
                .collect(Collectors.toSet());

        Map<String, BrandDocument> activeBrandsById = brandRepository
                .findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc().stream()
                .collect(Collectors.toMap(BrandDocument::getId, b -> b));

        Map<String, SpecTemplateDocument> activeTemplatesById = specTemplateRepository.findAll().stream()
                .filter(SpecTemplateDocument::isActive)
                .collect(Collectors.toMap(SpecTemplateDocument::getId, t -> t));

        return new CatalogSnapshot(categoriesById, activeCategoryIds, activeBrandsById, activeTemplatesById);
    }

    private List<Map<String, Object>> buildVisibleIndexDocuments(CatalogSnapshot snapshot) {
        if (snapshot.activeCategoryIds().isEmpty() || snapshot.activeBrandsById().isEmpty()) {
            return List.of();
        }
        Query query = new Query(new Criteria().andOperator(
                Criteria.where("status").is(ProductStatus.PUBLISHED),
                Criteria.where("categoryId").in(snapshot.activeCategoryIds()),
                Criteria.where("brandId").in(snapshot.activeBrandsById().keySet())
        ));
        List<ProductDocument> products = mongoTemplate.find(query, ProductDocument.class);
        List<Map<String, Object>> docs = new ArrayList<>(products.size());
        for (ProductDocument product : products) {
            Map<String, Object> mapped = mapSingleDocument(product, snapshot);
            if (mapped != null) {
                docs.add(mapped);
            }
        }
        return docs;
    }

    private Map<String, Object> mapSingleDocument(ProductDocument product, CatalogSnapshot snapshot) {
        CategoryDocument leafCategory = snapshot.categoriesById().get(product.getCategoryId());
        BrandDocument brand = snapshot.activeBrandsById().get(product.getBrandId());
        if (leafCategory == null || brand == null) {
            return null;
        }
        SpecTemplateDocument effectiveTemplate = productIndexMapper
                .resolveEffectiveTemplate(leafCategory, snapshot.categoriesById(), snapshot.activeTemplatesById())
                .map(ProductIndexMapper.ResolvedTemplateContext::template)
                .orElse(null);
        return productIndexMapper.toTypesenseDocument(
                product, brand, leafCategory, snapshot.categoriesById(), effectiveTemplate
        );
    }

    private void deleteStaleVersionedCollections(String aliasName, String currentCollection) {
        String versionPrefix = aliasName + "_v";
        try {
            for (CollectionInfo info : typesenseClient.listCollections()) {
                String name = info.name();
                if (name != null && name.startsWith(versionPrefix) && !name.equals(currentCollection)) {
                    typesenseClient.deleteCollectionQuietly(name);
                }
            }
        } catch (RuntimeException ex) {
            log.warn("Failed to list/delete stale Typesense collections: {}", ex.getMessage());
        }
    }

    private long nextCollectionTimestamp() {
        long now = Instant.now().toEpochMilli();
        return lastCollectionTimestamp.updateAndGet(prev -> Math.max(now, prev + 1L));
    }

    private String acquireRedisReindexLock() {
        if (redisTemplate == null) {
            return null;
        }
        String token = UUID.randomUUID().toString();
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(REINDEX_LOCK_KEY, token, LOCK_TTL);
            if (!Boolean.TRUE.equals(acquired)) {
                throw new AppException(
                        "REINDEX_IN_PROGRESS",
                        "A catalog search reindex is already in progress on another worker.",
                        HttpStatus.CONFLICT
                );
            }
            return token;
        } catch (AppException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("Redis reindex lock unavailable, falling back to local lock: {}", ex.getMessage());
            return null;
        }
    }

    private void releaseRedisReindexLock(String token) {
        if (redisTemplate == null || token == null) {
            return;
        }
        try {
            redisTemplate.execute(RELEASE_LOCK_SCRIPT, List.of(REINDEX_LOCK_KEY), token);
        } catch (RuntimeException ex) {
            log.warn("Failed to release Redis reindex lock: {}", ex.getMessage());
        }
    }

    private boolean isRedisReindexLockHeld() {
        if (redisTemplate == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(REINDEX_LOCK_KEY));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private void recordReindexMetadata(Instant completedAt, long durationMs) {
        this.lastReindexedAt = completedAt;
        this.lastReindexDurationMs = durationMs;
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(LAST_REINDEX_AT_KEY, completedAt.toString());
                redisTemplate.opsForValue().set(LAST_REINDEX_DURATION_KEY, String.valueOf(durationMs));
            } catch (RuntimeException ex) {
                log.debug("Failed to persist search reindex metadata in Redis: {}", ex.getMessage());
            }
        }
    }

    private Instant resolveLastReindexedAt() {
        if (lastReindexedAt != null) {
            return lastReindexedAt;
        }
        if (redisTemplate != null) {
            try {
                String raw = redisTemplate.opsForValue().get(LAST_REINDEX_AT_KEY);
                if (raw != null && !raw.isBlank()) {
                    return Instant.parse(raw);
                }
            } catch (RuntimeException ignored) {
                // ignore
            }
        }
        return null;
    }

    private Long resolveLastReindexDurationMs() {
        if (lastReindexDurationMs != null) {
            return lastReindexDurationMs;
        }
        if (redisTemplate != null) {
            try {
                String raw = redisTemplate.opsForValue().get(LAST_REINDEX_DURATION_KEY);
                if (raw != null && !raw.isBlank()) {
                    return Long.parseLong(raw);
                }
            } catch (RuntimeException ignored) {
                // ignore
            }
        }
        return null;
    }

    private record CatalogSnapshot(
            Map<String, CategoryDocument> categoriesById,
            Set<String> activeCategoryIds,
            Map<String, BrandDocument> activeBrandsById,
            Map<String, SpecTemplateDocument> activeTemplatesById
    ) {
    }
}
