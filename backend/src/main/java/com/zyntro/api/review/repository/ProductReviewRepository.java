package com.zyntro.api.review.repository;

import com.zyntro.api.review.domain.ProductReview;
import com.zyntro.api.review.domain.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductReviewRepository extends JpaRepository<ProductReview, UUID> {

    Optional<ProductReview> findByProductIdAndUserId(UUID productId, UUID userId);

    @Query("""
            SELECT r FROM ProductReview r
            WHERE r.productId = :productId
              AND r.status = com.zyntro.api.review.domain.ReviewStatus.PUBLISHED
              AND (:verifiedOnly = false OR r.verifiedPurchase = true)
              AND (:rating IS NULL OR r.rating = :rating)
            """)
    Page<ProductReview> findPublicReviews(
            @Param("productId") UUID productId,
            @Param("verifiedOnly") boolean verifiedOnly,
            @Param("rating") Short rating,
            Pageable pageable
    );

    @Query("""
            SELECT r FROM ProductReview r
            WHERE (:productId IS NULL OR r.productId = :productId)
              AND (:status IS NULL OR r.status = :status)
              AND (:verifiedPurchase IS NULL OR r.verifiedPurchase = :verifiedPurchase)
            """)
    Page<ProductReview> findAdminReviews(
            @Param("productId") UUID productId,
            @Param("status") ReviewStatus status,
            @Param("verifiedPurchase") Boolean verifiedPurchase,
            Pageable pageable
    );

    @Query("""
            SELECT r.rating AS rating,
                   COUNT(r) AS reviewCount,
                   SUM(CASE WHEN r.verifiedPurchase = true THEN 1 ELSE 0 END) AS verifiedCount
            FROM ProductReview r
            WHERE r.productId = :productId
              AND r.status = com.zyntro.api.review.domain.ReviewStatus.PUBLISHED
            GROUP BY r.rating
            """)
    List<RatingBucketProjection> aggregatePublishedRatings(@Param("productId") UUID productId);

    @Query("SELECT DISTINCT r.productId FROM ProductReview r")
    List<UUID> findDistinctProductIds();

    @Modifying
    @Query("UPDATE ProductReview r SET r.status = :deletedStatus WHERE r.productId = :productId AND r.status <> :deletedStatus")
    int softDeleteByProductId(@Param("productId") UUID productId, @Param("deletedStatus") ReviewStatus deletedStatus);

    interface RatingBucketProjection {
        short getRating();
        long getReviewCount();
        long getVerifiedCount();
    }
}
