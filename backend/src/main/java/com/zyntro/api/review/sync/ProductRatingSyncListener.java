package com.zyntro.api.review.sync;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ProductRatingSyncListener {

    private final ProductRatingSyncService ratingSyncService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProductRatingChanged(ProductRatingChangedEvent event) {
        if (event != null && event.productId() != null) {
            ratingSyncService.syncProductRating(event.productId());
        }
    }
}
