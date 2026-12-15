package com.zyntro.api.review.service;

import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.notification.retry.RetryExecutor;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.service.ProductService;
import com.zyntro.api.review.domain.ProductReview;
import com.zyntro.api.review.domain.ReviewStatus;
import com.zyntro.api.review.dto.AdminReviewDto;
import com.zyntro.api.review.dto.ProductReviewDto;
import com.zyntro.api.review.dto.ProductReviewsPageDto;
import com.zyntro.api.review.dto.ReviewModerationRequest;
import com.zyntro.api.review.dto.ReviewVerifyRequest;
import com.zyntro.api.review.dto.UpsertReviewRequest;
import com.zyntro.api.review.ratelimit.ReviewRateLimiter;
import com.zyntro.api.review.repository.ProductReviewRepository;
import com.zyntro.api.review.sync.ProductRatingChangedEvent;
import com.zyntro.api.review.sync.ProductRatingSyncService;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductReviewServiceTest {

    @Mock
    private ProductReviewRepository reviewRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductService productService;
    @Mock
    private ReviewRateLimiter rateLimiter;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private ProductRatingSyncService syncService;
    private ProductReviewService reviewService;
    private UUID productId;
    private UUID userId;
    private ZyntroPrincipal principal;
    private ProductDocument productDoc;
    private User activeUser;

    @BeforeEach
    void setUp() {
        RetryExecutor immediateRetry = (op, action) -> {
            action.run();
            return true;
        };
        syncService = new ProductRatingSyncService(reviewRepository, productService, immediateRetry);
        reviewService = new ProductReviewService(
                reviewRepository, userRepository, productService, rateLimiter, eventPublisher, syncService
        );

        productId = UUID.randomUUID();
        userId = UUID.randomUUID();
        principal = new ZyntroPrincipal(userId, Role.CUSTOMER, "jti-1", Instant.now().plusSeconds(300), Instant.now());
        productDoc = ProductDocument.builder()
                .id(productId.toString())
                .slug("iphone-16-pro")
                .ratingSummary(RatingSummary.empty())
                .build();
        activeUser = new User();
        activeUser.setId(userId);
        activeUser.setFullName("Karim Mansour");
        activeUser.setDeleted(false);
    }

    @Test
    void createReviewForcesUnverifiedRejectsDuplicatesAndPublishesSyncEvent() {
        when(productService.requirePublishedProductBySlug("iphone-16-pro")).thenReturn(productDoc);
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(activeUser));
        when(reviewRepository.findByProductIdAndUserId(productId, userId)).thenReturn(Optional.empty());
        when(reviewRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ProductReview r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });

        ProductReviewDto created = reviewService.createReview(
                "iphone-16-pro", principal, new UpsertReviewRequest(5, "Excellent OLED", "Very bright screen.")
        );
        assertFalse(created.verifiedPurchase());
        assertEquals(5, created.rating());
        assertEquals("Karim Mansour", created.authorName());
        verify(eventPublisher).publishEvent(new ProductRatingChangedEvent(productId));

        // Concurrent duplicate insert maps DataIntegrityViolationException to 409 CONFLICT (H5)
        doThrow(new DataIntegrityViolationException("uq_product_review_user")).when(reviewRepository).saveAndFlush(any());
        assertEquals("REVIEW_ALREADY_EXISTS", assertThrows(
                AppException.class,
                () -> reviewService.createReview("iphone-16-pro", principal, new UpsertReviewRequest(5, "Race", "Concurrent post"))
        ).getErrorCode());

        ProductReview existingActive = new ProductReview();
        existingActive.setStatus(ReviewStatus.PUBLISHED);
        when(reviewRepository.findByProductIdAndUserId(productId, userId)).thenReturn(Optional.of(existingActive));
        assertEquals("REVIEW_ALREADY_EXISTS", assertThrows(
                AppException.class,
                () -> reviewService.createReview("iphone-16-pro", principal, new UpsertReviewRequest(4, "Dup", "Dup"))
        ).getErrorCode());
    }

    @Test
    void adminVerifyModerationAnonymizedAuthorAndRatingSyncMath() {
        UUID reviewId = UUID.randomUUID();
        ProductReview row = new ProductReview();
        row.setId(reviewId);
        row.setProductId(productId);
        row.setUserId(userId);
        row.setRating((short) 4);
        row.setTitle("Solid");
        row.setComment("Works well.");
        row.setVerifiedPurchase(false);
        row.setStatus(ReviewStatus.PUBLISHED);

        when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(row));
        when(reviewRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));

        AdminReviewDto verified = reviewService.setVerifiedPurchase(reviewId, new ReviewVerifyRequest(true));
        assertTrue(verified.verifiedPurchase());

        AdminReviewDto hidden = reviewService.moderateReview(reviewId, new ReviewModerationRequest(ReviewStatus.HIDDEN));
        assertEquals(ReviewStatus.HIDDEN, hidden.status());

        // Deleted author renders safely as "Zyntro Customer" / "عميل Zyntro"
        User deletedUser = new User();
        deletedUser.setId(userId);
        deletedUser.anonymizeAndDelete();
        when(productService.requirePublishedProductBySlug("iphone-16-pro")).thenReturn(productDoc);
        when(reviewRepository.findPublicReviews(eq(productId), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(row)));
        when(reviewRepository.findByProductIdAndUserId(productId, userId)).thenReturn(Optional.empty());
        when(userRepository.findAllById(Set.of(userId))).thenReturn(List.of(deletedUser));

        ProductReviewsPageDto page = reviewService.listPublicReviews("iphone-16-pro", false, null, "newest", "ar", 0, 10, principal);
        assertEquals("عميل Zyntro", page.reviews().items().get(0).authorName());

        // Rating summary recomputation math (two 5-star + one 4-star = 14 / 3 = 4.67)
        when(reviewRepository.aggregatePublishedRatings(productId)).thenReturn(List.of(
                bucket((short) 5, 2L, 1L),
                bucket((short) 4, 1L, 1L)
        ));
        RatingSummary computed = syncService.syncProductRating(productId);
        ArgumentCaptor<RatingSummary> captor = ArgumentCaptor.forClass(RatingSummary.class);
        verify(productService).updateRatingSummaryAtomically(eq(productId.toString()), captor.capture());
        assertEquals(new BigDecimal("4.67"), captor.getValue().getAverageRating());
        assertEquals(3, computed.getReviewCount());
        assertEquals(2, computed.getVerifiedReviewCount());
        assertEquals(2, computed.getStar5());
        assertEquals(1, computed.getStar4());

        // Security S2: author cannot update or delete a moderator-HIDDEN review to re-publish
        when(productService.requirePublishedProductBySlug("iphone-16-pro")).thenReturn(productDoc);
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(activeUser));
        when(reviewRepository.findByProductIdAndUserId(productId, userId)).thenReturn(Optional.of(row));
        assertEquals("REVIEW_MODERATED", assertThrows(
                AppException.class,
                () -> reviewService.updateOwnReview("iphone-16-pro", principal, new UpsertReviewRequest(5, "Edit", "Bypass attempt"))
        ).getErrorCode());
        assertEquals("REVIEW_MODERATED", assertThrows(
                AppException.class,
                () -> reviewService.deleteOwnReview("iphone-16-pro", principal)
        ).getErrorCode());

        // Reconcile rejects unknown product UUIDs cleanly (H16)
        UUID missingId = UUID.randomUUID();
        when(productService.existsById(missingId.toString())).thenReturn(false);
        assertEquals("PRODUCT_NOT_FOUND", assertThrows(
                AppException.class,
                () -> reviewService.reconcileProductRating(missingId.toString())
        ).getErrorCode());

        // Author edit & soft delete succeed on PUBLISHED review
        row.setStatus(ReviewStatus.PUBLISHED);
        when(reviewRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ProductReviewDto updated = reviewService.updateOwnReview(
                "iphone-16-pro", principal, new UpsertReviewRequest(4, "Updated", "Still solid.")
        );
        assertEquals(4, updated.rating());
        reviewService.deleteOwnReview("iphone-16-pro", principal);
        assertEquals(ReviewStatus.DELETED, row.getStatus());
    }

    private ProductReviewRepository.RatingBucketProjection bucket(short rating, long count, long verified) {
        return new ProductReviewRepository.RatingBucketProjection() {
            @Override
            public short getRating() {
                return rating;
            }

            @Override
            public long getReviewCount() {
                return count;
            }

            @Override
            public long getVerifiedCount() {
                return verified;
            }
        };
    }
}
