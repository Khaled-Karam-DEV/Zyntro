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

    @Query(value = """
            SELECT
                oi.sku AS sku,
                MAX(oi.title_en) AS title_en,
                MAX(oi.title_ar) AS title_ar,
                COALESCE(SUM(oi.quantity), 0) AS units_sold,
                COALESCE(SUM(oi.line_total), 0) AS revenue_egp
            FROM order_items oi
            INNER JOIN orders o ON o.id = oi.order_id
            WHERE o.placed_at >= :since
              AND o.status NOT IN ('CANCELLED', 'PAYMENT_EXPIRED', 'AWAITING_PAYMENT')
            GROUP BY oi.sku
            ORDER BY revenue_egp DESC, units_sold DESC
            LIMIT 10
            """, nativeQuery = true)
    List<Object[]> findTopSkusSince(@Param("since") java.time.Instant since);
}
