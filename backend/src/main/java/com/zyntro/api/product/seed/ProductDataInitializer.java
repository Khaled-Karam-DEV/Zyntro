package com.zyntro.api.product.seed;

import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.media.dto.StoredMediaObject;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.seed.ProductSeedCatalog.SeedProductEntry;
import com.zyntro.api.product.service.ProductService;
import com.zyntro.api.review.domain.ProductReview;
import com.zyntro.api.review.domain.ReviewStatus;
import com.zyntro.api.review.repository.ProductReviewRepository;
import com.zyntro.api.review.sync.ProductRatingSyncService;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Idempotently bootstraps and upgrades the MongoDB product catalog (seed v2), resolves real binary
 * seed images under seed-media/ (with generated PNG fallback), uploads them into MinIO, and seeds
 * or re-syncs PostgreSQL product reviews.
 */
@Slf4j
@Component
@Order(20)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zyntro.catalog.seed-enabled", havingValue = "true", matchIfMissing = true)
public class ProductDataInitializer implements ApplicationRunner {

    static final String SEED_METADATA_COLLECTION = "seed_metadata";
    static final String SEED_METADATA_ID = "product_catalog_seed";
    static final int CURRENT_SEED_VERSION = 2;
    static final String OBSOLETE_PRODUCT_SLUG = "samsung-galaxy-s23-fe-5g";

    private static final List<String> MEDIA_EXTENSIONS = List.of(".jpg", ".jpeg", ".png", ".webp");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final SpecTemplateRepository specTemplateRepository;
    private final MediaStorageService mediaStorageService;
    private final ProductReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final ProductRatingSyncService ratingSyncService;
    private final CatalogCacheService catalogCacheService;
    private final MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        boolean storageReady = mediaStorageService.ensureBucketReady();

        try {
            runSeedOrUpgrade(storageReady, resolveSeedMediaDir());
            seedReviewsIfEmpty();
        } catch (RuntimeException ex) {
            log.warn("Product/review seed skipped or failed: {}", ex.getMessage());
        }
    }

    void runSeedOrUpgrade(boolean storageReady, Path seedMediaDir) {
        int storedVersion = readStoredSeedVersion();
        if (productRepository.count() == 0 || storedVersion < CURRENT_SEED_VERSION) {
            seedProductsAndMedia(storageReady, seedMediaDir);
        }
    }

    private int readStoredSeedVersion() {
        Document meta = mongoTemplate.findOne(
                Query.query(Criteria.where("_id").is(SEED_METADATA_ID)),
                Document.class,
                SEED_METADATA_COLLECTION
        );
        if (meta != null && meta.get("version") instanceof Number n) {
            return n.intValue();
        }
        return 0;
    }

    private void seedProductsAndMedia(boolean storageReady, Path seedMediaDir) {
        Map<String, CategoryDocument> categoriesBySlug = new HashMap<>();
        categoryRepository.findAll().forEach(c -> categoriesBySlug.put(c.getSlug(), c));

        Map<String, BrandDocument> brandsBySlug = new HashMap<>();
        brandRepository.findAll().forEach(b -> brandsBySlug.put(b.getSlug(), b));

        Map<String, SpecTemplateDocument> templatesBySlug = new HashMap<>();
        specTemplateRepository.findAll().forEach(t -> templatesBySlug.put(t.getSlug(), t));

        if (categoriesBySlug.isEmpty() || brandsBySlug.isEmpty() || templatesBySlug.isEmpty()) {
            log.warn("Skipping product seed because catalog categories, brands, or spec templates are empty.");
            return;
        }

        Instant now = Instant.now();
        List<SeedProductEntry> entries = ProductSeedCatalog.buildAll160(
                categoriesBySlug,
                brandsBySlug,
                templatesBySlug,
                mediaStorageService::buildPublicUrl,
                now
        );

        Map<String, ProductDocument> existingBySlug = new HashMap<>();
        productRepository.findAll().forEach(doc -> existingBySlug.put(doc.getSlug(), doc));

        productRepository.findBySlug(OBSOLETE_PRODUCT_SLUG).ifPresent(obsolete -> {
            productRepository.delete(obsolete);
            existingBySlug.remove(OBSOLETE_PRODUCT_SLUG);
            log.info("Deleted obsolete product '{}' during seed v{} upgrade.", OBSOLETE_PRODUCT_SLUG, CURRENT_SEED_VERSION);
        });

        List<UploadWorkItem> uploadTasks = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            final int idx = i;
            SeedProductEntry entry = entries.get(i);
            ProductDocument doc = entry.product();

            ProductDocument existing = existingBySlug.get(doc.getSlug());
            if (existing != null) {
                doc.setId(existing.getId());
                doc.setVersion(existing.getVersion());
                if (existing.getCreatedAt() != null) {
                    doc.setCreatedAt(existing.getCreatedAt());
                }
                if (existing.getPreviousSlugs() != null && !existing.getPreviousSlugs().isEmpty()) {
                    doc.setPreviousSlugs(existing.getPreviousSlugs());
                }
                if (existing.getRatingSummary() != null) {
                    doc.setRatingSummary(existing.getRatingSummary());
                }
            }

            List<ResolvedLocalMedia> localMedia = resolveLocalMediaForProduct(
                    seedMediaDir, entry.track(), doc.getSlug(), doc.getNameEn(), doc.getNameAr()
            );
            if (!localMedia.isEmpty()) {
                List<ProductMediaItem> realGallery = new ArrayList<>(localMedia.size());
                for (int m = 0; m < localMedia.size(); m++) {
                    ResolvedLocalMedia item = localMedia.get(m);
                    String key = item.objectKey();
                    realGallery.add(ProductMediaItem.builder()
                            .objectKey(key)
                            .url(mediaStorageService.buildPublicUrl(key))
                            .altEn(item.altEn())
                            .altAr(item.altAr())
                            .sortOrder(m)
                            .primary(m == 0)
                            .build());
                    uploadTasks.add(new UploadWorkItem(
                            key, item.filePath(), item.contentType(), true,
                            null, null, null, null, 0, 0
                    ));
                }
                doc.setGallery(realGallery);
                String primaryKey = realGallery.get(0).getObjectKey();
                if (doc.getVariants() != null) {
                    for (ProductVariant variant : doc.getVariants()) {
                        variant.setImageKeys(List.of(primaryKey));
                    }
                }
            } else {
                List<ProductMediaItem> fallbackGallery = doc.getGallery();
                if (fallbackGallery != null) {
                    for (int viewIdx = 0; viewIdx < fallbackGallery.size(); viewIdx++) {
                        String key = fallbackGallery.get(viewIdx).getObjectKey();
                        uploadTasks.add(new UploadWorkItem(
                                key, null, "image/png", false,
                                entry.track(), entry.brandName(), doc.getNameEn(), entry.specHighlight(), viewIdx + 1, idx
                        ));
                    }
                }
            }
        }

        AtomicInteger uploadedCount = new AtomicInteger();
        if (storageReady && !uploadTasks.isEmpty()) {
            Set<String> existingSeedKeys = mediaStorageService.listObjects("products/seed/").stream()
                    .map(StoredMediaObject::objectKey)
                    .collect(Collectors.toSet());
            ExecutorService pool = Executors.newFixedThreadPool(8);
            try {
                List<CompletableFuture<Void>> futures = new ArrayList<>();
                for (UploadWorkItem task : uploadTasks) {
                    if (!task.localRealFile() && existingSeedKeys.contains(task.objectKey())) {
                        continue;
                    }
                    futures.add(CompletableFuture.runAsync(() -> {
                        byte[] payload;
                        if (task.localRealFile()) {
                            try {
                                payload = Files.readAllBytes(task.filePath());
                            } catch (IOException ex) {
                                throw new UncheckedIOException("Failed to read seed media " + task.filePath(), ex);
                            }
                        } else {
                            payload = SeedProductImageGenerator.generateProductPng(
                                    task.track(),
                                    task.brandName(),
                                    task.productName(),
                                    task.specHighlight(),
                                    task.view(),
                                    task.paletteSeed()
                            );
                        }
                        mediaStorageService.putSeedObject(task.objectKey(), payload, task.contentType());
                        uploadedCount.incrementAndGet();
                    }, pool));
                }
                CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
            } finally {
                pool.shutdown();
            }
        }

        List<ProductDocument> docs = entries.stream().map(SeedProductEntry::product).toList();
        productRepository.saveAll(docs);

        resyncExistingPostgresReviews();
        recomputeProductCounts(categoriesBySlug, brandsBySlug);
        saveSeedMetadata(docs.size(), now);
        catalogCacheService.evictAll();

        log.info("Seeded/upgraded {} MongoDB products at seed v{} (uploaded {} media asset(s) to MinIO).",
                docs.size(), CURRENT_SEED_VERSION, uploadedCount.get());
    }

    private void resyncExistingPostgresReviews() {
        List<UUID> productIds = reviewRepository.findDistinctProductIds();
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        productIds.forEach(ratingSyncService::syncProductRating);
    }

    private void recomputeProductCounts(
            Map<String, CategoryDocument> categoriesBySlug,
            Map<String, BrandDocument> brandsBySlug
    ) {
        Set<String> catIds = categoriesBySlug.values().stream()
                .map(CategoryDocument::getId)
                .collect(Collectors.toSet());
        Set<String> brandIds = brandsBySlug.values().stream()
                .map(BrandDocument::getId)
                .collect(Collectors.toSet());
        ProductService.recomputeCategoryAndBrandCounts(productRepository, mongoTemplate, catIds, brandIds);
    }

    private void saveSeedMetadata(int productCount, Instant now) {
        mongoTemplate.upsert(
                Query.query(Criteria.where("_id").is(SEED_METADATA_ID)),
                new Update()
                        .set("version", CURRENT_SEED_VERSION)
                        .set("productCount", productCount)
                        .set("updatedAt", now),
                SEED_METADATA_COLLECTION
        );
    }

    static Path resolveSeedMediaDir() {
        for (Path candidate : List.of(Paths.get("seed-media"), Paths.get("backend", "seed-media"))) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private List<ResolvedLocalMedia> resolveLocalMediaForProduct(
            Path seedMediaDir,
            String track,
            String slug,
            String nameEn,
            String nameAr
    ) {
        if (seedMediaDir == null || !Files.isDirectory(seedMediaDir)) {
            return List.of();
        }
        Path trackDir = seedMediaDir.resolve(track);
        if (!Files.isDirectory(trackDir)) {
            return List.of();
        }

        List<ResolvedLocalMedia> resolved = new ArrayList<>(2);
        for (int view = 1; view <= 2; view++) {
            Path matchedFile = findViewFile(trackDir, slug, view);
            if (matchedFile == null) {
                continue;
            }
            try {
                byte[] header = new byte[12];
                int read = 0;
                try (InputStream in = Files.newInputStream(matchedFile)) {
                    while (read < header.length) {
                        int n = in.read(header, read, header.length - read);
                        if (n < 0) break;
                        read += n;
                    }
                }
                if (read == 0) {
                    continue;
                }
                byte[] sizedHeader = read == header.length ? header : java.util.Arrays.copyOf(header, read);
                MediaFormat format = detectImageFormat(matchedFile, sizedHeader);
                String objectKey = "products/seed/" + track + "/" + slug + "-" + view + "." + format.ext();
                String altEn = view == 1 ? nameEn + " studio front view" : nameEn + " alternate angle view";
                String altAr = view == 1 ? nameAr + " صورة أمامية" : nameAr + " زاوية عرض إضافية";
                resolved.add(new ResolvedLocalMedia(objectKey, matchedFile, format.mimeType(), altEn, altAr));
            } catch (IOException ex) {
                log.warn("Failed to inspect seed media file '{}': {}", matchedFile, ex.getMessage());
            }
        }
        return resolved;
    }

    private Path findViewFile(Path trackDir, String slug, int view) {
        for (String ext : MEDIA_EXTENSIONS) {
            Path candidate = trackDir.resolve(slug + "-" + view + ext);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    static MediaFormat detectImageFormat(Path file, byte[] bytes) {
        if (bytes.length >= 8
                && bytes[0] == (byte) 0x89
                && bytes[1] == 'P'
                && bytes[2] == 'N'
                && bytes[3] == 'G'
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return new MediaFormat("png", "image/png");
        }
        if (bytes.length >= 3
                && bytes[0] == (byte) 0xFF
                && bytes[1] == (byte) 0xD8
                && bytes[2] == (byte) 0xFF) {
            return new MediaFormat("jpg", "image/jpeg");
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new MediaFormat("webp", "image/webp");
        }
        String lower = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            return new MediaFormat("png", "image/png");
        }
        if (lower.endsWith(".webp")) {
            return new MediaFormat("webp", "image/webp");
        }
        return new MediaFormat("jpg", "image/jpeg");
    }

    private void seedReviewsIfEmpty() {
        if (reviewRepository.count() > 0) {
            return;
        }
        List<ProductDocument> products = productRepository.findAll();
        if (products.isEmpty()) {
            return;
        }

        List<User> demoUsers = ensureDemoReviewers();
        List<ProductDocument> sampleTargets = products.stream()
                .filter(ProductDocument::isFeatured)
                .limit(18)
                .toList();
        if (sampleTargets.isEmpty()) {
            sampleTargets = products.stream().limit(12).toList();
        }

        String[] titlesEn = {
                "Solid daily upgrade with fast shipping",
                "Impressive build quality and accurate specs",
                "Great value during Zyntro promotion"
        };
        String[] commentsEn = {
                "Matches the technical specs exactly and arrived sealed in official packaging.",
                "Performance and thermals feel reliable after 2 weeks of regular use.",
                "Clean unboxing experience and genuine hardware warranty coverage."
        };
        short[] ratings = {5, 4, 5};

        List<ProductReview> batch = new ArrayList<>();
        List<UUID> touchedProducts = new ArrayList<>();

        for (int pIdx = 0; pIdx < sampleTargets.size(); pIdx++) {
            ProductDocument product = sampleTargets.get(pIdx);
            UUID productUuid = UUID.fromString(product.getId());
            touchedProducts.add(productUuid);

            int reviewsForProduct = (pIdx % 2 == 0) ? 3 : 2;
            for (int uIdx = 0; uIdx < reviewsForProduct; uIdx++) {
                User reviewer = demoUsers.get(uIdx);
                ProductReview review = new ProductReview();
                review.setProductId(productUuid);
                review.setUserId(reviewer.getId());
                review.setRating(ratings[(pIdx + uIdx) % ratings.length]);
                review.setTitle(titlesEn[(pIdx + uIdx) % titlesEn.length]);
                review.setComment(commentsEn[(pIdx + uIdx) % commentsEn.length]);
                review.setVerifiedPurchase(uIdx != 1);
                review.setStatus(ReviewStatus.PUBLISHED);
                batch.add(review);
            }
        }

        reviewRepository.saveAll(batch);
        touchedProducts.forEach(ratingSyncService::syncProductRating);
        log.info("Seeded {} PostgreSQL product review(s) across {} product(s).", batch.size(), touchedProducts.size());
    }

    private List<User> ensureDemoReviewers() {
        record DemoUserSpec(String email, String fullName) {}
        List<DemoUserSpec> specs = List.of(
                new DemoUserSpec("karim.mansour@zyntro.demo", "Karim Mansour"),
                new DemoUserSpec("nour.elsherif@zyntro.demo", "Nour El-Sherif"),
                new DemoUserSpec("omar.hassan@zyntro.demo", "Omar Hassan")
        );

        List<User> result = new ArrayList<>(specs.size());
        for (DemoUserSpec spec : specs) {
            User user = userRepository.findByEmailIgnoreCaseAndDeletedFalse(spec.email())
                    .orElseGet(() -> {
                        User created = new User();
                        created.setEmail(spec.email());
                        created.setFullName(spec.fullName());
                        created.setRole(Role.CUSTOMER);
                        created.setEmailVerified(true);
                        created.setPhoneVerified(false);
                        created.setDeleted(false);
                        return userRepository.save(created);
                    });
            result.add(user);
        }
        return result;
    }

    record MediaFormat(String ext, String mimeType) {}

    private record ResolvedLocalMedia(String objectKey, Path filePath, String contentType, String altEn, String altAr) {}

    private record UploadWorkItem(
            String objectKey,
            Path filePath,
            String contentType,
            boolean localRealFile,
            String track,
            String brandName,
            String productName,
            String specHighlight,
            int view,
            int paletteSeed
    ) {}
}
