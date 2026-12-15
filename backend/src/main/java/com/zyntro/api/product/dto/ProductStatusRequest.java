package com.zyntro.api.product.dto;

import com.zyntro.api.product.domain.ProductStatus;
import jakarta.validation.constraints.NotNull;

public record ProductStatusRequest(
        @NotNull(message = "Product status is required.")
        ProductStatus status,
        Long version
) {
}
