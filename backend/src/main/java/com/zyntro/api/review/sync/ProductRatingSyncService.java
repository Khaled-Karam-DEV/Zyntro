package com.zyntro.api.review.sync;

import com.zyntro.api.notification.retry.RetryExecutor;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.service.ProductService;
import com.zyntro.api.review.repository.ProductReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

/** Recomputes exact product rating aggregates from PostgreSQL and syncs them into MongoDB with retry. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductRatingSyncService {

    private final ProductReviewRepository reviewRepository;
    private final ProductService productService;
    private final RetryExecutor retryExecutor;

    public RatingSummary syncProductRating(UUID productId) {
        RatingSummary summary = computeSummary(productId);
        boolean synced = retryExecutor.executeWithRetry(
                "syncProductRating:" + productId,
                () -> productService.updateRatingSummaryAtomically(productId.toString(), summary)
        );
        if (!synced) {
            log.warn("Failed to sync PostgreSQL rating summary to MongoDB for product '{}' after retries.", productId);
        }
        return summary;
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
