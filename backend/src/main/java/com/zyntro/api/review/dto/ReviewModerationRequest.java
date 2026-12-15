package com.zyntro.api.review.dto;

import com.zyntro.api.review.domain.ReviewStatus;
import jakarta.validation.constraints.NotNull;

public record ReviewModerationRequest(
        @NotNull(message = "Review status is required.")
        ReviewStatus status
) {
}
