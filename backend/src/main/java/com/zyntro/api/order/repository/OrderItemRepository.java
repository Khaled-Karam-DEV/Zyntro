package com.zyntro.api.order.repository;

import com.zyntro.api.order.domain.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

    List<OrderItem> findByOrderId(UUID orderId);

    List<OrderItem> findByOrderIdIn(Collection<UUID> orderIds);

    @Query("""
            SELECT COUNT(oi) > 0
            FROM OrderItem oi
            JOIN Order o ON o.id = oi.orderId
            WHERE o.userId = :userId
              AND oi.productId = :productId
              AND o.status = com.zyntro.api.order.domain.OrderStatus.DELIVERED
            """)
    boolean existsDeliveredOrderForUserAndProduct(
            @Param("userId") UUID userId,
            @Param("productId") UUID productId
    );
}
