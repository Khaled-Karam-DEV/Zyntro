package com.zyntro.api.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.cart.config.CartProperties;
import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.cart.store.CartStore;
import com.zyntro.api.cart.store.CartStore.StoredCart;
import com.zyntro.api.cart.store.CartStore.StoredCartItem;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.delivery.domain.FulfillmentType;
import com.zyntro.api.delivery.service.DeliveryEstimatorService;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderItem;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.domain.InstallmentPlan;
import com.zyntro.api.payment.domain.PaymentTransaction;
import com.zyntro.api.payment.domain.PaymentTransactionStatus;
import com.zyntro.api.payment.domain.ProductSellerOffer;
import com.zyntro.api.payment.dto.PaymentDtos.InstallmentPlanDto;
import com.zyntro.api.payment.repository.InstallmentPlanRepository;
import com.zyntro.api.payment.repository.PaymentTransactionRepository;
import com.zyntro.api.payment.repository.ProductSellerOfferRepository;
import com.zyntro.api.payment.service.InstallmentCalculatorService.CachedPlan;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InstallmentAndOfferTest {

    @Test
    void installmentBigDecimalMathMatchesZeroInterestAndAprWithFees() {
        CachedPlan zeroPlan = new CachedPlan(
                "VALU_12M_ZERO", "VALU", "valU", "BNPL", 12,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("1000.00"), new BigDecimal("250000.00"), true
        );
        InstallmentPlanDto zeroResult = InstallmentCalculatorService.computePlan(new BigDecimal("45999.00"), zeroPlan);
        assertTrue(zeroResult.zeroInterest());
        assertEquals(new BigDecimal("0.00"), zeroResult.downPayment());
        assertEquals(new BigDecimal("0.00"), zeroResult.adminFee());
        assertEquals(new BigDecimal("0.00"), zeroResult.interestTotal());
        assertEquals(new BigDecimal("3833.25"), zeroResult.monthlyAmount());
        assertEquals(new BigDecimal("45999.00"), zeroResult.totalPayable());

        // APR 18%, 2% admin fee, 10% down payment, 24 months on 10,000.00 EGP
        // down = 1000.00, financed = 9000.00, admin = 180.00, interest = 9000 * 0.18 * 2 = 3240.00
        // totalFinanced = 12420.00, monthly = 517.50, totalPayable = 13420.00
        CachedPlan aprPlan = new CachedPlan(
                "VALU_24M_STD", "VALU", "valU", "BNPL", 24,
                new BigDecimal("18.000"), new BigDecimal("2.00"), new BigDecimal("10.00"),
                new BigDecimal("2000.00"), new BigDecimal("250000.00"), false
        );
        InstallmentPlanDto aprResult = InstallmentCalculatorService.computePlan(new BigDecimal("10000.00"), aprPlan);
        assertEquals(new BigDecimal("1000.00"), aprResult.downPayment());
        assertEquals(new BigDecimal("9000.00"), aprResult.financedPrincipal());
        assertEquals(new BigDecimal("180.00"), aprResult.adminFee());
        assertEquals(new BigDecimal("3240.00"), aprResult.interestTotal());
        assertEquals(new BigDecimal("517.50"), aprResult.monthlyAmount());
        assertEquals(new BigDecimal("13420.00"), aprResult.totalPayable());
    }

    @Test
    @SuppressWarnings("unchecked")
    void calculatorFallsBackToPostgresWhenRedisUnavailableAndValidatesPlanErrors() {
        InstallmentPlanRepository planRepo = mock(InstallmentPlanRepository.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(any())).thenThrow(new QueryTimeoutException("Redis down"));

        InstallmentPlan dbPlan = new InstallmentPlan();
        dbPlan.setPlanCode("CIB_12M_ZERO");
        dbPlan.setProviderCode("CIB");
        dbPlan.setProviderNameEn("CIB");
        dbPlan.setProviderNameAr("البنك التجاري الدولي");
        dbPlan.setProviderType("BANK");
        dbPlan.setTenureMonths(12);
        dbPlan.setAnnualInterestRate(BigDecimal.ZERO);
        dbPlan.setAdminFeePct(BigDecimal.ZERO);
        dbPlan.setDownPaymentPct(BigDecimal.ZERO);
        dbPlan.setMinAmount(new BigDecimal("1000.00"));
        dbPlan.setMaxAmount(new BigDecimal("500000.00"));
        dbPlan.setActive(true);
        when(planRepo.findByActiveTrueOrderBySortOrderAsc()).thenReturn(List.of(dbPlan));
        when(planRepo.findByPlanCodeIgnoreCaseAndActiveTrue("CIB_12M_ZERO")).thenReturn(Optional.of(dbPlan));

        PaymentProperties props = new PaymentProperties("sandbox", true, "", 15, 300, true, 60000, 1800, true, null);
        InstallmentCalculatorService service = new InstallmentCalculatorService(
                planRepo, mock(ProductRepository.class), mock(CategoryRepository.class),
                mock(BrandRepository.class), mock(SkuInventoryRepository.class),
                redis, new ObjectMapper(), props
        );

        var calc = service.calculateForAmount(new BigDecimal("12000.00"), "en");
        assertTrue(calc.eligible());
        assertEquals(new BigDecimal("1000.00"), calc.lowestMonthlyAmount());

        AppException reqEx = assertThrows(AppException.class,
                () -> service.resolveAndValidatePlanSnapshot(" ", new BigDecimal("12000.00"), "en"));
        assertEquals("INSTALLMENT_PLAN_REQUIRED", reqEx.getErrorCode());

        AppException nfEx = assertThrows(AppException.class,
                () -> service.resolveAndValidatePlanSnapshot("UNKNOWN_PLAN", new BigDecimal("12000.00"), "en"));
        assertEquals("INSTALLMENT_PLAN_NOT_FOUND", nfEx.getErrorCode());

        AppException ineligEx = assertThrows(AppException.class,
                () -> service.resolveAndValidatePlanSnapshot("CIB_12M_ZERO", new BigDecimal("500.00"), "en"));
        assertEquals("INSTALLMENT_PLAN_INELIGIBLE", ineligEx.getErrorCode());
    }

    @Test
    void reaperExpiresOverdueOrderAndReleasesReservedStockAndCoupon() {
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository itemRepo = mock(OrderItemRepository.class);
        OrderStatusHistoryRepository historyRepo = mock(OrderStatusHistoryRepository.class);
        PaymentTransactionRepository txnRepo = mock(PaymentTransactionRepository.class);
        SkuInventoryRepository invRepo = mock(SkuInventoryRepository.class);
        SkuLockService lockService = skus -> () -> {};
        CouponService couponService = mock(CouponService.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        PaymentExpiryService expiryService = new PaymentExpiryService(
                orderRepo, itemRepo, historyRepo, txnRepo, invRepo, lockService, couponService, publisher
        );

        UUID orderId = UUID.randomUUID();
        Order order = new Order();
        order.setId(orderId);
        order.setOrderNumber("ZYN-2026-EXP01");
        order.setStatus(OrderStatus.AWAITING_PAYMENT);
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setReservationExpiresAt(Instant.now().minusSeconds(120));

        OrderItem item = new OrderItem();
        item.setOrderId(orderId);
        item.setProductId(UUID.randomUUID());
        item.setSku("SKU-RES-1");
        item.setQuantity(3);

        PaymentTransaction txn = new PaymentTransaction();
        txn.setId(UUID.randomUUID());
        txn.setOrderId(orderId);
        txn.setStatus(PaymentTransactionStatus.INITIATED);

        when(orderRepo.findById(orderId)).thenReturn(Optional.of(order));
        when(itemRepo.findByOrderId(orderId)).thenReturn(List.of(item));
        when(txnRepo.findByOrderIdAndStatus(orderId, PaymentTransactionStatus.INITIATED)).thenReturn(List.of(txn));

        boolean expired = expiryService.expireOrderById(orderId, Instant.now());
        assertTrue(expired);
        assertEquals(OrderStatus.PAYMENT_EXPIRED, order.getStatus());
        assertEquals(PaymentStatus.EXPIRED, order.getPaymentStatus());
        assertEquals(PaymentTransactionStatus.EXPIRED, txn.getStatus());
        verify(invRepo).releaseReservedQty("SKU-RES-1", 3);
        verify(couponService).releaseRedemptionsForOrder(orderId);
    }

    @Test
    void cartHydratesPartnerSellerOfferUsingBaseSkuProductAndOfferPrice() {
        CartStore cartStore = mock(CartStore.class);
        SkuInventoryRepository invRepo = mock(SkuInventoryRepository.class);
        ProductRepository productRepo = mock(ProductRepository.class);
        CategoryRepository catRepo = mock(CategoryRepository.class);
        BrandRepository brandRepo = mock(BrandRepository.class);
        ProductSellerOfferRepository offerRepo = mock(ProductSellerOfferRepository.class);

        CartService cartService = new CartService(
                cartStore, new CartProperties(30, 14, 25, 10), invRepo, productRepo,
                catRepo, brandRepo, mock(MediaStorageService.class),
                mock(DeliveryEstimatorService.class), mock(CouponService.class), offerRepo
        );

        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String baseSku = "SAM-S26U-512-BLK";
        String offerSku = baseSku + "__SLR_TECHMART";

        when(cartStore.loadUserCart(userId.toString())).thenReturn(new StoredCart(
                List.of(new StoredCartItem(offerSku, 1, Instant.now())), null
        ));

        SkuInventory offerInv = new SkuInventory();
        offerInv.setSku(offerSku);
        offerInv.setProductId(productId);
        offerInv.setPrice(new BigDecimal("58499.00"));
        offerInv.setAvailableQty(6);
        offerInv.setActive(true);
        when(invRepo.findBySkuIn(Set.of(offerSku))).thenReturn(List.of(offerInv));

        ProductSellerOffer offer = new ProductSellerOffer();
        offer.setOfferSku(offerSku);
        offer.setBaseSku(baseSku);
        offer.setProductId(productId);
        offer.setSellerCode("TECHMART");
        offer.setSellerNameEn("TechMart Egypt");
        offer.setSellerNameAr("تك مارت مصر");
        offer.setFulfilledByZyntro(true);
        offer.setActive(true);
        when(offerRepo.findByOfferSkuIn(Set.of(offerSku))).thenReturn(List.of(offer));

        ProductVariant variant = ProductVariant.builder().sku(baseSku).labelEn("512GB").labelAr("512GB").active(true).price(new BigDecimal("59999.00")).build();
        ProductDocument product = ProductDocument.builder()
                .id(productId.toString())
                .slug("samsung-galaxy-s26-ultra")
                .brandId("b1")
                .categoryId("c1")
                .status(ProductStatus.PUBLISHED)
                .nameEn("Galaxy S26 Ultra")
                .nameAr("جالاكسي S26 ألترا")
                .variants(List.of(variant))
                .build();
        when(productRepo.findByVariantsSkuIn(Set.of(baseSku))).thenReturn(List.of(product));
        when(brandRepo.findAllById(any())).thenReturn(List.of(BrandDocument.builder().id("b1").slug("samsung").nameEn("Samsung").nameAr("سامسونج").active(true).build()));
        when(catRepo.findAllById(any())).thenReturn(List.of(CategoryDocument.builder().id("c1").slug("phones").nameEn("Phones").nameAr("هواتف").active(true).build()));

        var cart = cartService.getCart(userId, null, "en", null, null, FulfillmentType.HOME_DELIVERY);
        assertEquals(1, cart.items().size());
        assertEquals(offerSku, cart.items().get(0).sku());
        assertEquals(new BigDecimal("58499.00"), cart.items().get(0).unitPrice());
        assertEquals("TechMart Egypt", cart.items().get(0).sellerName());
        assertTrue(cart.items().get(0).fulfilledByZyntro());
    }
}
