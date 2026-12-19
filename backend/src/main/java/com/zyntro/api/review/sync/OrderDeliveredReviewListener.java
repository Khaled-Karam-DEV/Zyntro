package com.zyntro.api.review.sync;

import com.zyntro.api.order.event.OrderEvents.OrderDeliveredEvent;
import com.zyntro.api.review.domain.ProductReview;
import com.zyntro.api.review.repository.ProductReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/**
 * M-REV-ORDER: Upgrades existing customer reviews to verified_purchase = true once their order
 * containing that product reaches DELIVERED.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderDeliveredReviewListener {

    private final ProductReviewRepository reviewRepository;
    private final ApplicationEventPublisher eventPublisher;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onOrderDelivered(OrderDeliveredEvent event) {
        if (event == null || event.userId() == null || event.productIds() == null) {
            return;
        }
        for (UUID productId : event.productIds()) {
            try {
                ProductReview review = reviewRepository.findByProductIdAndUserId(productId, event.userId()).orElse(null);
                if (review != null && !review.isVerifiedPurchase()) {
                    review.setVerifiedPurchase(true);
                    reviewRepository.save(review);
                    eventPublisher.publishEvent(new ProductRatingChangedEvent(productId));
                }
            } catch (RuntimeException ex) {
                log.warn("Failed to upgrade verified purchase flag for product {} user {}: {}",
                        productId, event.userId(), ex.getMessage());
            }
        }
    }
}
