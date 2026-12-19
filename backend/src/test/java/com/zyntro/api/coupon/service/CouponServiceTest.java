package com.zyntro.api.coupon.service;

import com.zyntro.api.coupon.domain.Coupon;
import com.zyntro.api.coupon.domain.DiscountType;
import com.zyntro.api.coupon.dto.CouponDtos.CouponItemInput;
import com.zyntro.api.coupon.dto.CouponDtos.SetSlugAncestors;
import com.zyntro.api.coupon.repository.CouponRedemptionRepository;
import com.zyntro.api.coupon.repository.CouponRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CouponServiceTest {

    @Test
    void percentageCouponAppliesMaxCapAndCategoryScope() {
        CouponRepository couponRepo = mock(CouponRepository.class);
        CouponRedemptionRepository redemptionRepo = mock(CouponRedemptionRepository.class);
        CouponService service = new CouponService(couponRepo, redemptionRepo);

        Coupon c = new Coupon();
        c.setId(UUID.randomUUID());
        c.setCode("WELCOME10");
        c.setDescriptionEn("10% off");
        c.setDescriptionAr("خصم 10%");
        c.setDiscountType(DiscountType.PERCENTAGE);
        c.setDiscountValue(new BigDecimal("10.00"));
        c.setMinOrderSubtotal(new BigDecimal("5000.00"));
        c.setMaxDiscountAmount(new BigDecimal("2000.00"));
        c.setPerUserLimit(1);
        c.setActive(true);

        UUID userId = UUID.randomUUID();
        when(couponRepo.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(c));
        when(redemptionRepo.countByCouponIdAndUserIdAndReleasedFalse(c.getId(), userId)).thenReturn(0L);

        var eval = service.evaluate(
                "welcome10",
                userId,
                List.of(new CouponItemInput("smartphones", new SetSlugAncestors(Set.of("phones")), "apple", new BigDecimal("40000.00"))),
                new BigDecimal("40000.00"),
                false
        );

        assertTrue(eval.valid());
        assertEquals(new BigDecimal("2000.00"), eval.discountAmount());
    }

    @Test
    void expiredCouponIsRejected() {
        CouponRepository couponRepo = mock(CouponRepository.class);
        CouponRedemptionRepository redemptionRepo = mock(CouponRedemptionRepository.class);
        CouponService service = new CouponService(couponRepo, redemptionRepo);

        Coupon c = new Coupon();
        c.setId(UUID.randomUUID());
        c.setCode("OLD50");
        c.setDiscountType(DiscountType.FIXED_AMOUNT);
        c.setDiscountValue(new BigDecimal("50.00"));
        c.setExpiresAt(Instant.now().minusSeconds(60));
        c.setActive(true);

        when(couponRepo.findByCodeIgnoreCase("OLD50")).thenReturn(Optional.of(c));

        var eval = service.evaluate("OLD50", null, List.of(), new BigDecimal("5000.00"), false);
        assertFalse(eval.valid());
        assertEquals("COUPON_EXPIRED", eval.errorCode());
    }

    @Test
    void perUserLimitBlocksRepeatUsage() {
        CouponRepository couponRepo = mock(CouponRepository.class);
        CouponRedemptionRepository redemptionRepo = mock(CouponRedemptionRepository.class);
        CouponService service = new CouponService(couponRepo, redemptionRepo);

        Coupon c = new Coupon();
        c.setId(UUID.randomUUID());
        c.setCode("ONCE");
        c.setDiscountType(DiscountType.FIXED_AMOUNT);
        c.setDiscountValue(new BigDecimal("500.00"));
        c.setMinOrderSubtotal(new BigDecimal("1000.00"));
        c.setPerUserLimit(1);
        c.setActive(true);

        UUID userId = UUID.randomUUID();
        when(couponRepo.findByCodeIgnoreCase("ONCE")).thenReturn(Optional.of(c));
        when(redemptionRepo.countByCouponIdAndUserIdAndReleasedFalse(c.getId(), userId)).thenReturn(1L);

        var eval = service.evaluate("ONCE", userId, List.of(), new BigDecimal("5000.00"), false);
        assertFalse(eval.valid());
        assertEquals("COUPON_USER_LIMIT_REACHED", eval.errorCode());
    }

    @Test
    void redeemAtomicallyLocksCouponRowBeforeCountingPerUserUses() {
        CouponRepository couponRepo = mock(CouponRepository.class);
        CouponRedemptionRepository redemptionRepo = mock(CouponRedemptionRepository.class);
        CouponService service = new CouponService(couponRepo, redemptionRepo);

        UUID couponId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Coupon c = new Coupon();
        c.setId(couponId);
        c.setPerUserLimit(1);

        when(couponRepo.incrementUsedCount(couponId)).thenReturn(1);
        when(couponRepo.findById(couponId)).thenReturn(Optional.of(c));
        when(redemptionRepo.countByCouponIdAndUserIdAndReleasedFalse(couponId, userId)).thenReturn(0L);

        service.redeemAtomically(couponId, orderId, userId, new BigDecimal("500.00"));

        InOrder order = Mockito.inOrder(couponRepo, redemptionRepo);
        order.verify(couponRepo).incrementUsedCount(couponId);
        order.verify(redemptionRepo).countByCouponIdAndUserIdAndReleasedFalse(couponId, userId);
    }
}
