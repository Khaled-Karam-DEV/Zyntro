package com.zyntro.api.coupon.repository;

import com.zyntro.api.coupon.domain.CouponRedemption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CouponRedemptionRepository extends JpaRepository<CouponRedemption, UUID> {

    long countByCouponIdAndUserIdAndReleasedFalse(UUID couponId, UUID userId);

    List<CouponRedemption> findByOrderIdAndReleasedFalse(UUID orderId);
}
