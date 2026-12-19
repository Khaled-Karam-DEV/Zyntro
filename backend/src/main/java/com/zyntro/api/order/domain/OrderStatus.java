package com.zyntro.api.order.domain;

public enum OrderStatus {
    PENDING_CONFIRMATION,
    CONFIRMED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
