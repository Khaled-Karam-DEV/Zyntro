package com.zyntro.api.review.sync;

import com.zyntro.api.product.service.ProductDeletedEvent;
import com.zyntro.api.review.domain.ReviewStatus;
import com.zyntro.api.review.repository.ProductReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Soft-deletes PostgreSQL reviews when their backing MongoDB product document is deleted by an admin. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductReviewCleanupListener {

    private final ProductReviewRepository reviewRepository;

    @Transactional
    @EventListener
    public void onProductDeleted(ProductDeletedEvent event) {
        if (event == null || event.productId() == null) {
            return;
        }
        try {
            int updated = reviewRepository.softDeleteByProductId(event.productId(), ReviewStatus.DELETED);
            if (updated > 0) {
                log.info("Soft-deleted {} orphaned review(s) for deleted product '{}'.", updated, event.productId());
            }
        } catch (RuntimeException ex) {
            log.warn("Failed to clean up reviews for deleted product '{}': {}", event.productId(), ex.getMessage());
        }
    }
}
