package com.zyntro.api.review.sync;

import com.zyntro.api.order.event.OrderEvents.OrderDeliveredEvent;
import com.zyntro.api.review.domain.ProductReview;
import com.zyntro.api.review.repository.ProductReviewRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderDeliveredReviewListenerTest {

    @Test
    void upgradesExistingReviewToVerifiedPurchaseWhenOrderDelivered() {
        ProductReviewRepository reviewRepo = mock(ProductReviewRepository.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        OrderDeliveredReviewListener listener = new OrderDeliveredReviewListener(reviewRepo, publisher);

        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        ProductReview review = new ProductReview();
        review.setProductId(productId);
        review.setUserId(userId);
        review.setVerifiedPurchase(false);

        when(reviewRepo.findByProductIdAndUserId(productId, userId)).thenReturn(Optional.of(review));

        listener.onOrderDelivered(new OrderDeliveredEvent(orderId, userId, Set.of(productId)));

        assertTrue(review.isVerifiedPurchase());
        verify(reviewRepo).save(review);
        verify(publisher).publishEvent(any(ProductRatingChangedEvent.class));
    }
}
