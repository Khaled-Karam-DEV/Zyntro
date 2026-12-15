package com.zyntro.api.review.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.product.dto.ProductDetailDto;
import com.zyntro.api.review.domain.ReviewStatus;
import com.zyntro.api.review.dto.AdminReviewDto;
import com.zyntro.api.review.dto.ReviewModerationRequest;
import com.zyntro.api.review.dto.ReviewVerifyRequest;
import com.zyntro.api.review.service.ProductReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/reviews")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminReviewController {

    private final ProductReviewService reviewService;

    @GetMapping
    public ApiResponse<PagedResponse<AdminReviewDto>> listAdminReviews(
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) ReviewStatus status,
            @RequestParam(required = false) Boolean verifiedPurchase,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(reviewService.listAdminReviews(productId, status, verifiedPurchase, page, size));
    }

    @PatchMapping("/{id}/verify")
    public ApiResponse<AdminReviewDto> toggleVerifiedPurchase(
            @PathVariable UUID id,
            @Valid @RequestBody ReviewVerifyRequest request
    ) {
        return ApiResponse.ok(reviewService.setVerifiedPurchase(id, request), "Review verification status updated.");
    }

    @PatchMapping("/{id}/moderation")
    public ApiResponse<AdminReviewDto> moderateReview(
            @PathVariable UUID id,
            @Valid @RequestBody ReviewModerationRequest request
    ) {
        return ApiResponse.ok(reviewService.moderateReview(id, request), "Review moderation status updated.");
    }

    @PostMapping("/reconcile/{productId}")
    public ApiResponse<ProductDetailDto.RatingSummaryDto> reconcileProductRating(@PathVariable String productId) {
        return ApiResponse.ok(reviewService.reconcileProductRating(productId), "Product rating summary reconciled.");
    }
}
