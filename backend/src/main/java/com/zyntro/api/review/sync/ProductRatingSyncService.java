package com.zyntro.api.review.sync;

import com.zyntro.api.notification.retry.RetryExecutor;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.service.ProductService;
import com.zyntro.api.review.repository.ProductReviewRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** Recomputes exact product rating aggregates from PostgreSQL and syncs them into MongoDB with retry and per-product locking. */
@Slf4j
@Service
public class ProductRatingSyncService {

    private static final String LOCK_PREFIX = "zyntro:lock:rating-sync:";
    private static final Duration LOCK_TTL = Duration.ofSeconds(5);
    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end",
            Long.class
    );

    private final ProductReviewRepository reviewRepository;
    private final ProductService productService;
    private final RetryExecutor retryExecutor;
    private final StringRedisTemplate redisTemplate;

    public ProductRatingSyncService(
            ProductReviewRepository reviewRepository,
            ProductService productService,
            RetryExecutor retryExecutor
    ) {
        this(reviewRepository, productService, retryExecutor, null);
    }

    @Autowired
    public ProductRatingSyncService(
            ProductReviewRepository reviewRepository,
            ProductService productService,
            RetryExecutor retryExecutor,
            @Autowired(required = false) StringRedisTemplate redisTemplate
    ) {
        this.reviewRepository = reviewRepository;
        this.productService = productService;
        this.retryExecutor = retryExecutor;
        this.redisTemplate = redisTemplate;
    }

    public RatingSummary syncProductRating(UUID productId) {
        String lockKey = LOCK_PREFIX + productId;
        String lockToken = tryAcquireLock(lockKey);
        try {
            RatingSummary summary = computeSummary(productId);
            boolean synced = retryExecutor.executeWithRetry(
                    "syncProductRating:" + productId,
                    () -> productService.updateRatingSummaryAtomically(productId.toString(), summary)
            );
            if (!synced) {
                log.warn("Failed to sync PostgreSQL rating summary to MongoDB for product '{}' after retries.", productId);
            }
            return summary;
        } finally {
            releaseLock(lockKey, lockToken);
        }
    }

    private String tryAcquireLock(String lockKey) {
        if (redisTemplate == null) {
            return null;
        }
        String token = UUID.randomUUID().toString();
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                Boolean ok = redisTemplate.opsForValue().setIfAbsent(lockKey, token, LOCK_TTL);
                if (Boolean.TRUE.equals(ok)) {
                    return token;
                }
                Thread.sleep(60L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return null;
            } catch (RuntimeException ex) {
                log.warn("Redis rating-sync lock unavailable, proceeding without lock: {}", ex.getMessage());
                return null;
            }
        }
        return null;
    }

    private void releaseLock(String lockKey, String lockToken) {
        if (redisTemplate == null || lockToken == null) {
            return;
        }
        try {
            redisTemplate.execute(RELEASE_LOCK_SCRIPT, List.of(lockKey), lockToken);
        } catch (RuntimeException ex) {
            log.warn("Failed to release rating-sync lock '{}': {}", lockKey, ex.getMessage());
        }
    }

    public RatingSummary computeSummary(UUID productId) {
        List<ProductReviewRepository.RatingBucketProjection> buckets =
                reviewRepository.aggregatePublishedRatings(productId);
        if (buckets == null || buckets.isEmpty()) {
            return RatingSummary.empty();
        }

        int star1 = 0;
        int star2 = 0;
        int star3 = 0;
        int star4 = 0;
        int star5 = 0;
        long totalCount = 0;
        long verifiedCount = 0;
        long weightedSum = 0;

        for (ProductReviewRepository.RatingBucketProjection bucket : buckets) {
            int count = (int) bucket.getReviewCount();
            int verified = (int) bucket.getVerifiedCount();
            totalCount += count;
            verifiedCount += verified;
            weightedSum += (long) bucket.getRating() * count;
            switch (bucket.getRating()) {
                case 1 -> star1 += count;
                case 2 -> star2 += count;
                case 3 -> star3 += count;
                case 4 -> star4 += count;
                case 5 -> star5 += count;
                default -> { }
            }
        }

        BigDecimal avg = totalCount == 0
                ? new BigDecimal("0.00")
                : BigDecimal.valueOf(weightedSum).divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP);

        return RatingSummary.builder()
                .averageRating(avg)
                .reviewCount((int) totalCount)
                .verifiedReviewCount((int) verifiedCount)
                .star1(star1)
                .star2(star2)
                .star3(star3)
                .star4(star4)
                .star5(star5)
                .build();
    }
}
