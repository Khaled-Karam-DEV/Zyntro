package com.zyntro.api.review.sync;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProductRatingSyncListener {

    private final ProductRatingSyncService ratingSyncService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProductRatingChanged(ProductRatingChangedEvent event) {
        if (event == null || event.productId() == null) {
            return;
        }
        try {
            ratingSyncService.syncProductRating(event.productId());
        } catch (RuntimeException ex) {
            log.warn("Post-commit rating sync failed for product '{}': {}", event.productId(), ex.getMessage());
        }
    }
}
