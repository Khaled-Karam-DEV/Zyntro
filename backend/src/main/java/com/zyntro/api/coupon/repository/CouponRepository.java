package com.zyntro.api.coupon.repository;

import com.zyntro.api.coupon.domain.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CouponRepository extends JpaRepository<Coupon, UUID> {

    Optional<Coupon> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<Coupon> findAllByOrderByCreatedAtDesc();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Coupon c
            SET c.usedCount = c.usedCount + 1,
                c.version = c.version + 1,
                c.updatedAt = CURRENT_TIMESTAMP
            WHERE c.id = :couponId
              AND c.active = true
              AND (c.usageLimit IS NULL OR c.usedCount < c.usageLimit)
            """)
    int incrementUsedCount(@Param("couponId") UUID couponId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Coupon c
            SET c.usedCount = CASE WHEN c.usedCount > 0 THEN c.usedCount - 1 ELSE 0 END,
                c.version = c.version + 1,
                c.updatedAt = CURRENT_TIMESTAMP
            WHERE c.id = :couponId
            """)
    int decrementUsedCount(@Param("couponId") UUID couponId);
}
