package com.zyntro.api.review.dto;

import java.time.Instant;

public record ProductReviewDto(
        String id,
        String productId,
        String authorName,
        int rating,
        String title,
        String comment,
        boolean verifiedPurchase,
        boolean ownReview,
        Instant createdAt,
        Instant updatedAt
) {
}
