package com.zyntro.api.review.dto;

import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.product.dto.ProductDetailDto;

public record ProductReviewsPageDto(
        ProductDetailDto.RatingSummaryDto summary,
        PagedResponse<ProductReviewDto> reviews,
        ProductReviewDto myReview
) {
}
