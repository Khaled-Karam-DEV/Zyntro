package com.zyntro.api.wishlist.dto;

import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class WishlistDtos {

    private WishlistDtos() {
    }

    public record WishlistAddRequest(
            @Size(max = 100) String sku
    ) {
    }

    public record WishlistItemDto(
            UUID id,
            UUID productId,
            String productSlug,
            String sku,
            String title,
            String brandName,
            String imageUrl,
            BigDecimal price,
            BigDecimal compareAtPrice,
            int availableQty,
            boolean inStock,
            Instant addedAt
    ) {
    }
}
