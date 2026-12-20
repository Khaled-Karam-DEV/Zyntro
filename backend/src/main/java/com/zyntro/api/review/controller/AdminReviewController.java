package com.zyntro.api.review.controller;

import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequiredArgsConstructor
public class AdminReviewController {

    private final ProductReviewService reviewService;
    private final AdminAuditService adminAuditService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CATALOG_MANAGER', 'SUPPORT')")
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
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CATALOG_MANAGER')")
    public ApiResponse<AdminReviewDto> toggleVerifiedPurchase(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody ReviewVerifyRequest request
    ) {
        AdminReviewDto updated = reviewService.setVerifiedPurchase(id, request);
        adminAuditService.record(principal, "REVIEW_VERIFY", "PRODUCT_REVIEW", id.toString(), null, updated);
        return ApiResponse.ok(updated, "Review verification status updated.");
    }

    @PatchMapping("/{id}/moderation")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CATALOG_MANAGER', 'SUPPORT')")
    public ApiResponse<AdminReviewDto> moderateReview(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody ReviewModerationRequest request
    ) {
        AdminReviewDto updated = reviewService.moderateReview(id, request);
        adminAuditService.record(principal, "REVIEW_MODERATE", "PRODUCT_REVIEW", id.toString(), null, updated);
        return ApiResponse.ok(updated, "Review moderation status updated.");
    }

    @PostMapping("/reconcile/{productId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CATALOG_MANAGER')")
    public ApiResponse<ProductDetailDto.RatingSummaryDto> reconcileProductRating(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String productId
    ) {
        ProductDetailDto.RatingSummaryDto summary = reviewService.reconcileProductRating(productId);
        adminAuditService.record(principal, "REVIEW_RECONCILE", "PRODUCT", productId, null, summary);
        return ApiResponse.ok(summary, "Product rating summary reconciled.");
    }
}
