package com.zyntro.api.review.service;

import java.util.UUID;

public interface DeliveredPurchaseChecker {

    boolean hasDeliveredPurchase(UUID userId, UUID productId);
}
