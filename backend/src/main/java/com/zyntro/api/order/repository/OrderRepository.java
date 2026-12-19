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
}
