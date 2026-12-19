package com.zyntro.api.order.event;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

public final class OrderEvents {

    private OrderEvents() {
    }

    public record OrderPlacedEvent(
            UUID orderId,
            String orderNumber,
            UUID userId,
            String userEmail,
            String userFullName,
            BigDecimal grandTotal,
            String currency,
            int totalItems
    ) {
    }

    public record OrderDeliveredEvent(
            UUID orderId,
            UUID userId,
            Set<UUID> productIds
    ) {
    }
}
