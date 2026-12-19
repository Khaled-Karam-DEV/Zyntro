package com.zyntro.api.order.service;

import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.review.service.DeliveredPurchaseChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderDeliveredPurchaseCheckerImpl implements DeliveredPurchaseChecker {

    private final OrderItemRepository orderItemRepository;

    @Override
    public boolean hasDeliveredPurchase(UUID userId, UUID productId) {
        if (userId == null || productId == null) {
            return false;
        }
        return orderItemRepository.existsDeliveredOrderForUserAndProduct(userId, productId);
    }
}
