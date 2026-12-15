package com.zyntro.api.review.dto;

import jakarta.validation.constraints.NotNull;

public record ReviewVerifyRequest(
        @NotNull(message = "verifiedPurchase flag is required.")
        Boolean verifiedPurchase
) {
}
