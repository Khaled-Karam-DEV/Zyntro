package com.zyntro.api.cart.dto;

import com.zyntro.api.delivery.domain.FulfillmentType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class CartDtos {

    private CartDtos() {
    }

    public record AddCartItemRequest(
            @NotBlank @Size(max = 100) String sku,
            @Min(1) @Max(10) int quantity
    ) {
    }

    public record UpdateCartItemRequest(
            @Min(1) @Max(10) int quantity
    ) {
    }

    public record ApplyCouponRequest(
            @NotBlank @Size(min = 3, max = 50) String code
    ) {
    }

    public record CartItemDto(
            UUID productId,
            String productSlug,
            String sku,
            String title,
            String variantLabel,
            String imageUrl,
            String brandName,
            String brandSlug,
            String categorySlug,
            BigDecimal unitPrice,
            BigDecimal compareAtPrice,
            int quantity,
            int availableQty,
            BigDecimal lineTotal,
            boolean inStock,
            boolean available,
            boolean heavyAppliance,
            String sellerName,
            boolean fulfilledByZyntro
    ) {
        public CartItemDto(
                UUID productId,
                String productSlug,
                String sku,
                String title,
                String variantLabel,
                String imageUrl,
                String brandName,
                String brandSlug,
                String categorySlug,
                BigDecimal unitPrice,
                BigDecimal compareAtPrice,
                int quantity,
                int availableQty,
                BigDecimal lineTotal,
                boolean inStock,
                boolean available,
                boolean heavyAppliance
        ) {
            this(productId, productSlug, sku, title, variantLabel, imageUrl, brandName, brandSlug, categorySlug,
                    unitPrice, compareAtPrice, quantity, availableQty, lineTotal, inStock, available, heavyAppliance,
                    null, true);
        }
    }

    public record CartWarningDto(
            String code,
            String sku,
            String message
    ) {
    }

    public record CartDto(
            List<CartItemDto> items,
            int itemCount,
            int totalQuantity,
            BigDecimal subtotal,
            String couponCode,
            String couponDescription,
            BigDecimal discountTotal,
            FulfillmentType fulfillmentType,
            BigDecimal shippingFee,
            boolean freeShipping,
            BigDecimal amountForFreeShipping,
            BigDecimal grandTotal,
            boolean hasHeavyAppliance,
            boolean deliveryAvailable,
            String deliveryUnavailableReason,
            String estimatedDeliveryText,
            List<CartWarningDto> warnings
    ) {
    }
}
