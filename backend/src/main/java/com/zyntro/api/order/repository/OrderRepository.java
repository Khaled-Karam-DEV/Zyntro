package com.zyntro.api.order.repository;

import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    Optional<Order> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    boolean existsByOrderNumber(String orderNumber);

    Optional<Order> findByIdAndUserId(UUID id, UUID userId);

    Page<Order> findByUserIdOrderByPlacedAtDesc(UUID userId, Pageable pageable);

    Page<Order> findByStatusOrderByPlacedAtDesc(OrderStatus status, Pageable pageable);

    Page<Order> findAllByOrderByPlacedAtDesc(Pageable pageable);

    @Query("""
            SELECT o FROM Order o
            WHERE o.status = com.zyntro.api.order.domain.OrderStatus.AWAITING_PAYMENT
              AND o.reservationExpiresAt IS NOT NULL
              AND o.reservationExpiresAt <= :now
            ORDER BY o.reservationExpiresAt ASC
            """)
    List<Order> findExpiredAwaitingPayment(@Param("now") Instant now, Pageable pageable);

    @Query(value = """
            SELECT
                COUNT(*) AS total_orders,
                COALESCE(SUM(CASE WHEN status NOT IN ('CANCELLED', 'PAYMENT_EXPIRED', 'AWAITING_PAYMENT') THEN grand_total ELSE 0 END), 0) AS total_gmv_egp,
                COALESCE(SUM(CASE WHEN status = 'PENDING_CONFIRMATION' THEN 1 ELSE 0 END), 0) AS pending_confirmation_orders,
                COALESCE(SUM(CASE WHEN status = 'AWAITING_PAYMENT' THEN 1 ELSE 0 END), 0) AS awaiting_payment_orders,
                COALESCE(SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END), 0) AS delivered_orders,
                COALESCE(SUM(CASE WHEN status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_orders,
                COALESCE(SUM(CASE WHEN payment_method <> 'COD' AND payment_status = 'PAID' THEN 1 ELSE 0 END), 0) AS paid_online_orders
            FROM orders
            WHERE placed_at >= :since
            """, nativeQuery = true)
    List<Object[]> summarizeAnalyticsSince(@Param("since") Instant since);

    @Query(value = """
            SELECT
                TO_CHAR(placed_at AT TIME ZONE 'UTC', 'YYYY-MM-DD') AS day_key,
                COUNT(*) AS order_count,
                COALESCE(SUM(CASE WHEN status NOT IN ('CANCELLED', 'PAYMENT_EXPIRED', 'AWAITING_PAYMENT') THEN grand_total ELSE 0 END), 0) AS gmv_egp
            FROM orders
            WHERE placed_at >= :since
            GROUP BY day_key
            ORDER BY day_key ASC
            """, nativeQuery = true)
    List<Object[]> aggregateDailyAnalyticsSince(@Param("since") Instant since);
}
