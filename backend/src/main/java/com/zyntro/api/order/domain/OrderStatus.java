package com.zyntro.api.order.domain;

public enum OrderStatus {
    AWAITING_PAYMENT,
    PENDING_CONFIRMATION,
    CONFIRMED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    PAYMENT_EXPIRED,
    PAID_OUT_OF_STOCK
}
