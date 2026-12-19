package com.zyntro.api.payment.event;

import java.math.BigDecimal;
import java.util.UUID;

public final class PaymentEvents {

    private PaymentEvents() {
    }

    public record OrderCartClearEvent(UUID userId, String orderNumber) {
    }

    public record OrderPaidEvent(
            UUID orderId,
            String orderNumber,
            UUID userId,
            String userEmail,
            String userFullName,
            BigDecimal grandTotal,
            String currency,
            int totalItems,
            String paymentMethodLabel,
            boolean lateReclaimed
    ) {
    }

    public record OrderPaidOutOfStockEvent(
            UUID orderId,
            String orderNumber,
            UUID userId,
            String userEmail,
            String userFullName,
            BigDecimal grandTotal,
            String currency,
            boolean refundedAutomatically
    ) {
    }
}
