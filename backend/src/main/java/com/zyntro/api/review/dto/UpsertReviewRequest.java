package com.zyntro.api.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpsertReviewRequest(
        @NotNull(message = "Rating is required.")
        @Min(value = 1, message = "Rating must be between 1 and 5.")
        @Max(value = 5, message = "Rating must be between 1 and 5.")
        Integer rating,

        @NotBlank(message = "Review title is required.")
        @Size(max = 140, message = "Review title must not exceed 140 characters.")
        String title,

        @NotBlank(message = "Review comment is required.")
        @Size(max = 2000, message = "Review comment must not exceed 2000 characters.")
        String comment
) {
}
