package com.zyntro.api.review.service;

import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.dto.ProductDetailDto;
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
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductReviewService {

    private static final int MAX_PAGE = 500;
    private static final int MAX_PAGE_SIZE = 30;

    private final ProductReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final ProductService productService;
    private final ReviewRateLimiter reviewRateLimiter;
    private final ApplicationEventPublisher eventPublisher;
    private final ProductRatingSyncService ratingSyncService;

    @Autowired(required = false)
    private DeliveredPurchaseChecker deliveredPurchaseChecker;

    @Transactional(readOnly = true)
    public ProductReviewsPageDto listPublicReviews(
            String rawSlug,
            boolean verifiedOnly,
            Integer ratingFilter,
            String rawSort,
            String rawLocale,
            int rawPage,
            int rawSize,
            ZyntroPrincipal principal
    ) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        ProductDocument product = productService.requirePublishedProductBySlug(rawSlug);
        UUID productUuid = parseUuid(product.getId(), "PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);

        Short validRating = null;
        if (ratingFilter != null) {
            if (ratingFilter < 1 || ratingFilter > 5) {
                throw new AppException("INVALID_RATING_FILTER", "Rating filter must be between 1 and 5.", HttpStatus.BAD_REQUEST);
            }
            validRating = ratingFilter.shortValue();
        }

        int page = Math.max(0, Math.min(rawPage, MAX_PAGE));
        int size = rawSize <= 0 ? 10 : Math.min(rawSize, MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(page, size, resolveReviewSort(rawSort));

        Page<ProductReview> reviewPage = reviewRepository.findPublicReviews(productUuid, verifiedOnly, validRating, pageable);
        Set<UUID> authorIds = new HashSet<>();
        reviewPage.getContent().forEach(r -> authorIds.add(r.getUserId()));

        ProductReview ownRow = null;
        if (principal != null && principal.userId() != null) {
            ownRow = reviewRepository.findByProductIdAndUserId(productUuid, principal.userId())
                    .filter(r -> r.getStatus() == ReviewStatus.PUBLISHED)
                    .orElse(null);
            if (ownRow != null) {
                authorIds.add(ownRow.getUserId());
            }
        }

        Map<UUID, User> usersById = loadUsersMap(authorIds);
        UUID currentUserId = principal == null ? null : principal.userId();

        PagedResponse<ProductReviewDto> paged = PagedResponse.from(
                reviewPage,
                r -> toPublicDto(r, usersById.get(r.getUserId()), currentUserId, arabic)
        );
        ProductReviewDto myReviewDto = ownRow == null
                ? null
                : toPublicDto(ownRow, usersById.get(ownRow.getUserId()), currentUserId, arabic);

        ProductDetailDto.RatingSummaryDto summaryDto = ProductDetailDto.RatingSummaryDto.from(product.getRatingSummary());
        return new ProductReviewsPageDto(summaryDto, paged, myReviewDto);
    }

    @Transactional
    public ProductReviewDto createReview(String rawSlug, ZyntroPrincipal principal, UpsertReviewRequest request) {
        UUID userId = requireUserId(principal);
        reviewRateLimiter.checkAndConsume(userId);

        UUID productUuid = requirePublishedProductUuid(rawSlug);
        User author = userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "Active user account not found.", HttpStatus.UNAUTHORIZED));

        ProductReview entity = reviewRepository.findByProductIdAndUserId(productUuid, userId)
                .map(existing -> {
                    if (existing.getStatus() != ReviewStatus.DELETED) {
                        throw new AppException(
                                "REVIEW_ALREADY_EXISTS",
                                "You have already reviewed this product. Edit your existing review instead.",
                                HttpStatus.CONFLICT
                        );
                    }
                    return existing;
                })
                .orElseGet(ProductReview::new);

        entity.setProductId(productUuid);
        entity.setUserId(userId);
        entity.setRating(request.rating().shortValue());
        entity.setTitle(request.title().trim());
        entity.setComment(request.comment().trim());
        boolean verified = deliveredPurchaseChecker != null
                && deliveredPurchaseChecker.hasDeliveredPurchase(userId, productUuid);
        entity.setVerifiedPurchase(verified);
        entity.setStatus(ReviewStatus.PUBLISHED);

        ProductReview saved;
        try {
            saved = reviewRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new AppException(
                    "REVIEW_ALREADY_EXISTS",
                    "You have already reviewed this product. Edit your existing review instead.",
                    HttpStatus.CONFLICT
            );
        }
        eventPublisher.publishEvent(new ProductRatingChangedEvent(productUuid));
        return toPublicDto(saved, author, userId, false);
    }

    @Transactional
    public ProductReviewDto updateOwnReview(String rawSlug, ZyntroPrincipal principal, UpsertReviewRequest request) {
        UUID userId = requireUserId(principal);
        reviewRateLimiter.checkAndConsume(userId);

        UUID productUuid = requirePublishedProductUuid(rawSlug);
        User author = userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "Active user account not found.", HttpStatus.UNAUTHORIZED));

        ProductReview existing = requireEditableOwnReview(productUuid, userId);

        existing.setRating(request.rating().shortValue());
        existing.setTitle(request.title().trim());
        existing.setComment(request.comment().trim());
        ProductReview saved = reviewRepository.save(existing);

        eventPublisher.publishEvent(new ProductRatingChangedEvent(productUuid));
        return toPublicDto(saved, author, userId, false);
    }

    @Transactional
    public void deleteOwnReview(String rawSlug, ZyntroPrincipal principal) {
        UUID userId = requireUserId(principal);
        reviewRateLimiter.checkAndConsume(userId);

        UUID productUuid = requirePublishedProductUuid(rawSlug);
        userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "Active user account not found.", HttpStatus.UNAUTHORIZED));

        ProductReview existing = requireEditableOwnReview(productUuid, userId);

        existing.setStatus(ReviewStatus.DELETED);
        reviewRepository.save(existing);
        eventPublisher.publishEvent(new ProductRatingChangedEvent(productUuid));
    }

    private UUID requirePublishedProductUuid(String rawSlug) {
        ProductDocument product = productService.requirePublishedProductBySlug(rawSlug);
        return parseUuid(product.getId(), "PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
    }

    private ProductReview requireEditableOwnReview(UUID productUuid, UUID userId) {
        ProductReview existing = reviewRepository.findByProductIdAndUserId(productUuid, userId)
                .orElseThrow(() -> new AppException("REVIEW_NOT_FOUND", "Your review for this product was not found.", HttpStatus.NOT_FOUND));
        if (existing.getStatus() == ReviewStatus.HIDDEN) {
            throw new AppException(
                    "REVIEW_MODERATED",
                    "This review has been moderated by an administrator and cannot be modified or deleted.",
                    HttpStatus.FORBIDDEN
            );
        }
        if (existing.getStatus() != ReviewStatus.PUBLISHED) {
            throw new AppException("REVIEW_NOT_FOUND", "Your review for this product was not found.", HttpStatus.NOT_FOUND);
        }
        return existing;
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminReviewDto> listAdminReviews(
            String rawProductId,
            ReviewStatus status,
            Boolean verifiedPurchase,
            int rawPage,
            int rawSize
    ) {
        UUID productUuid = null;
        String cleanProductId = CatalogValidationSupport.cleanOptionalText(rawProductId);
        if (cleanProductId != null) {
            productUuid = parseUuid(cleanProductId, "INVALID_PRODUCT_ID", "Invalid product ID format.", HttpStatus.BAD_REQUEST);
        }

        int page = Math.max(0, Math.min(rawPage, MAX_PAGE));
        int size = rawSize <= 0 ? 20 : Math.min(rawSize, MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<ProductReview> reviewPage = reviewRepository.findAdminReviews(productUuid, status, verifiedPurchase, pageable);
        Set<UUID> authorIds = new HashSet<>();
        reviewPage.getContent().forEach(r -> authorIds.add(r.getUserId()));
        Map<UUID, User> usersById = loadUsersMap(authorIds);

        return PagedResponse.from(reviewPage, r -> toAdminDto(r, usersById.get(r.getUserId())));
    }

    @Transactional
    public AdminReviewDto setVerifiedPurchase(UUID reviewId, ReviewVerifyRequest request) {
        ProductReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new AppException("REVIEW_NOT_FOUND", "Review not found.", HttpStatus.NOT_FOUND));

        review.setVerifiedPurchase(Boolean.TRUE.equals(request.verifiedPurchase()));
        ProductReview saved = reviewRepository.save(review);
        User author = userRepository.findById(saved.getUserId()).orElse(null);
        eventPublisher.publishEvent(new ProductRatingChangedEvent(saved.getProductId()));
        return toAdminDto(saved, author);
    }

    @Transactional
    public AdminReviewDto moderateReview(UUID reviewId, ReviewModerationRequest request) {
        ProductReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new AppException("REVIEW_NOT_FOUND", "Review not found.", HttpStatus.NOT_FOUND));

        review.setStatus(request.status());
        ProductReview saved = reviewRepository.save(review);
        User author = userRepository.findById(saved.getUserId()).orElse(null);
        eventPublisher.publishEvent(new ProductRatingChangedEvent(saved.getProductId()));
        return toAdminDto(saved, author);
    }

    public ProductDetailDto.RatingSummaryDto reconcileProductRating(String productId) {
        UUID productUuid = parseUuid(productId, "INVALID_PRODUCT_ID", "Invalid product ID format.", HttpStatus.BAD_REQUEST);
        if (!productService.existsById(productUuid.toString())) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        RatingSummary summary = ratingSyncService.syncProductRating(productUuid);
        return ProductDetailDto.RatingSummaryDto.from(summary);
    }

    private ProductReviewDto toPublicDto(ProductReview review, User author, UUID currentUserId, boolean arabic) {
        return new ProductReviewDto(
                review.getId().toString(),
                review.getProductId().toString(),
                resolveDisplayAuthorName(author, arabic),
                review.getRating(),
                review.getTitle(),
                review.getComment(),
                review.isVerifiedPurchase(),
                currentUserId != null && Objects.equals(currentUserId, review.getUserId()),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }

    private AdminReviewDto toAdminDto(ProductReview review, User author) {
        return new AdminReviewDto(
                review.getId().toString(),
                review.getProductId().toString(),
                review.getUserId().toString(),
                resolveDisplayAuthorName(author, false),
                review.getRating(),
                review.getTitle(),
                review.getComment(),
                review.isVerifiedPurchase(),
                review.getStatus(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }

    private String resolveDisplayAuthorName(User author, boolean arabic) {
        if (author == null || author.isDeleted() || author.getFullName() == null || author.getFullName().isBlank()) {
            return arabic ? "عميل Zyntro" : "Zyntro Customer";
        }
        return author.getFullName();
    }

    private Map<UUID, User> loadUsersMap(Set<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, User> map = new HashMap<>();
        userRepository.findAllById(userIds).forEach(u -> map.put(u.getId(), u));
        return map;
    }

    private Sort resolveReviewSort(String rawSort) {
        if (rawSort == null) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        return switch (rawSort.trim().toLowerCase(Locale.ROOT)) {
            case "highest", "rating_desc" -> Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("createdAt"));
            case "lowest", "rating_asc" -> Sort.by(Sort.Order.asc("rating"), Sort.Order.desc("createdAt"));
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    private UUID requireUserId(ZyntroPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            throw new AppException("UNAUTHORIZED", "Authentication is required.", HttpStatus.UNAUTHORIZED);
        }
        return principal.userId();
    }

    private UUID parseUuid(String raw, String errorCode, String message, HttpStatus status) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            throw new AppException(errorCode, message, status);
        }
    }
}
