package com.zyntro.api.review.controller;

import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.review.dto.ProductReviewDto;
import com.zyntro.api.review.dto.ProductReviewsPageDto;
import com.zyntro.api.review.dto.UpsertReviewRequest;
import com.zyntro.api.review.service.ProductReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products/{slug}/reviews")
@RequiredArgsConstructor
public class ProductReviewController {

    private final ProductReviewService reviewService;

    @GetMapping
    public ApiResponse<ProductReviewsPageDto> listReviews(
            @PathVariable String slug,
            @RequestParam(defaultValue = "false") boolean verifiedOnly,
            @RequestParam(required = false) Integer rating,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal ZyntroPrincipal principal
    ) {
        return ApiResponse.ok(reviewService.listPublicReviews(
                slug, verifiedOnly, rating, sort, locale, page, size, principal
        ));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<ProductReviewDto> createReview(
            @PathVariable String slug,
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody UpsertReviewRequest request
    ) {
        return ApiResponse.ok(reviewService.createReview(slug, principal, request), "Review submitted.");
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<ProductReviewDto> updateOwnReview(
            @PathVariable String slug,
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody UpsertReviewRequest request
    ) {
        return ApiResponse.ok(reviewService.updateOwnReview(slug, principal, request), "Review updated.");
    }

    @DeleteMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> deleteOwnReview(
            @PathVariable String slug,
            @AuthenticationPrincipal ZyntroPrincipal principal
    ) {
        reviewService.deleteOwnReview(slug, principal);
        return ApiResponse.ok(null, "Review removed.");
    }
}
