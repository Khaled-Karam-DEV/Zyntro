package com.zyntro.api.review.dto;

import com.zyntro.api.review.domain.ReviewStatus;

import java.time.Instant;

public record AdminReviewDto(
        String id,
        String productId,
        String userId,
        String authorName,
        int rating,
        String title,
        String comment,
        boolean verifiedPurchase,
        ReviewStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
