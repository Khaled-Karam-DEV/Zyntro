package com.zyntro.api.order.service;

import com.zyntro.api.cart.dto.CartDtos.CartDto;
import com.zyntro.api.cart.dto.CartDtos.CartItemDto;
import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.cart.service.CartService.HydratedCart;
import com.zyntro.api.cart.service.CartService.HydratedCartLine;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.delivery.domain.FulfillmentType;
import com.zyntro.api.delivery.service.DeliveryEstimatorService.CartDeliveryEstimate;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.order.config.CheckoutProperties;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderItem;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.order.dto.OrderDtos.CheckoutRequest;
import com.zyntro.api.order.dto.OrderDtos.CheckoutResult;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.gateway.PaymentGatewayRegistry;
import com.zyntro.api.payment.repository.PaymentTransactionRepository;
import com.zyntro.api.payment.service.InstallmentCalculatorService;
import com.zyntro.api.payment.service.PaymentSessionService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.AddressRepository;
import com.zyntro.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderCheckoutServiceTest {

    @Test
    void idempotencyKeyReplayReturnsExistingOrderWithoutDecrementingStock() {
        CartService cartService = mock(CartService.class);
        SkuLockService lockService = skus -> () -> {};
        SkuInventoryRepository inventoryRepo = mock(SkuInventoryRepository.class);
        CouponService couponService = mock(CouponService.class);
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository itemRepo = mock(OrderItemRepository.class);
        OrderStatusHistoryRepository historyRepo = mock(OrderStatusHistoryRepository.class);
        AddressRepository addressRepo = mock(AddressRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        PaymentProperties paymentProps = new PaymentProperties("sandbox", true, "", 15, 300, true, 60000, 1800, true, null);
        InstallmentCalculatorService installmentService = mock(InstallmentCalculatorService.class);
        PaymentSessionService sessionService = mock(PaymentSessionService.class);
        when(sessionService.findLatestSessionDto(any())).thenReturn(Optional.empty());

        OrderCheckoutService service = new OrderCheckoutService(
                cartService, lockService, inventoryRepo, couponService,
                orderRepo, itemRepo, historyRepo, addressRepo, userRepo,
                new CheckoutProperties(new CheckoutProperties.Cod(false, new BigDecimal("150000.00"))),
                paymentProps, installmentService, sessionService,
                publisher
        );

        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        Order existing = new Order();
        existing.setId(orderId);
        existing.setUserId(userId);
        existing.setOrderNumber("ZYN-2026-123456");
        existing.setStatus(OrderStatus.PENDING_CONFIRMATION);
        existing.setFulfillmentType(FulfillmentType.STORE_PICKUP);
        existing.setPaymentMethod(PaymentMethod.COD);
        existing.setPaymentStatus(PaymentStatus.PENDING);
        existing.setSubtotal(new BigDecimal("10000.00"));
        existing.setGrandTotal(new BigDecimal("10000.00"));

        when(orderRepo.findByUserIdAndIdempotencyKey(userId, "idem-1")).thenReturn(Optional.of(existing));
        when(itemRepo.findByOrderId(orderId)).thenReturn(List.of());
        when(historyRepo.findByOrderIdOrderByCreatedAtAsc(orderId)).thenReturn(List.of());

        CheckoutRequest req = new CheckoutRequest(
                FulfillmentType.STORE_PICKUP, null, UUID.randomUUID(),
                PaymentMethod.COD, null, new BigDecimal("10000.00"), null
        );
        CheckoutResult result = service.checkoutCod(userId, "idem-1", req, "en");

        assertTrue(result.replayed());
        assertEquals("ZYN-2026-123456", result.order().orderNumber());
        verify(inventoryRepo, never()).decrementAvailableQty(any(), eq(1));
    }

    @Test
    void priceMismatchThrowsCartPriceChangedAndDoesNotDecrementStock() {
        CartService cartService = mock(CartService.class);
        SkuLockService lockService = skus -> () -> {};
        SkuInventoryRepository inventoryRepo = mock(SkuInventoryRepository.class);
        CouponService couponService = mock(CouponService.class);
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository itemRepo = mock(OrderItemRepository.class);
        OrderStatusHistoryRepository historyRepo = mock(OrderStatusHistoryRepository.class);
        AddressRepository addressRepo = mock(AddressRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        PaymentProperties paymentProps = new PaymentProperties("sandbox", true, "", 15, 300, true, 60000, 1800, true, null);
        InstallmentCalculatorService installmentService = mock(InstallmentCalculatorService.class);
        PaymentSessionService sessionService = mock(PaymentSessionService.class);
        when(sessionService.findLatestSessionDto(any())).thenReturn(Optional.empty());

        OrderCheckoutService service = new OrderCheckoutService(
                cartService, lockService, inventoryRepo, couponService,
                orderRepo, itemRepo, historyRepo, addressRepo, userRepo,
                new CheckoutProperties(new CheckoutProperties.Cod(false, new BigDecimal("150000.00"))),
                paymentProps, installmentService, sessionService,
                publisher
        );

        UUID userId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("a@b.com");
        user.setFullName("Ali");
        when(userRepo.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));
        when(orderRepo.findByUserIdAndIdempotencyKey(any(), any())).thenReturn(Optional.empty());

        UUID productId = UUID.randomUUID();
        CartItemDto itemDto = new CartItemDto(
                productId, "tv-55", "SKU-TV-55", "TV 55", "55\"", null,
                "LG", "lg", "tvs", new BigDecimal("25000.00"), null,
                1, 5, new BigDecimal("25000.00"), true, true, false
        );
        CartDto cartDto = new CartDto(
                List.of(itemDto), 1, 1, new BigDecimal("25000.00"), null, null, BigDecimal.ZERO,
                FulfillmentType.STORE_PICKUP, BigDecimal.ZERO, true, BigDecimal.ZERO,
                new BigDecimal("25000.00"), false, true, null, "Pickup", List.of()
        );
        CartDeliveryEstimate estimate = new CartDeliveryEstimate(
                FulfillmentType.STORE_PICKUP, null, branchId, "cairo-nasr", "Nasr Branch", "Cairo",
                false, true, null, BigDecimal.ZERO, true, BigDecimal.ZERO, "Pickup", null, null
        );
        HydratedCart hydrated = new HydratedCart(
                cartDto,
                List.of(new HydratedCartLine(itemDto, new ProductDocument(), new ProductVariant(), new CategoryDocument(), Set.of(), new BrandDocument(), false)),
                null,
                estimate
        );
        when(cartService.hydrateForCheckout(eq(userId), eq("en"), any(), eq(branchId), eq(FulfillmentType.STORE_PICKUP), any()))
                .thenReturn(hydrated);

        CheckoutRequest req = new CheckoutRequest(
                FulfillmentType.STORE_PICKUP, null, branchId,
                PaymentMethod.COD, null, new BigDecimal("22000.00"), null
        );
        AppException ex = assertThrows(AppException.class, () -> service.checkoutCod(userId, "idem-price", req, "en"));
        assertEquals("CART_PRICE_CHANGED", ex.getErrorCode());
        verify(inventoryRepo, never()).decrementAvailableQty(any(), eq(1));
    }

    @Test
    void cancellingPendingOrderRestoresInventoryAndReleasesCoupon() {
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository itemRepo = mock(OrderItemRepository.class);
        OrderStatusHistoryRepository historyRepo = mock(OrderStatusHistoryRepository.class);
        SkuInventoryRepository inventoryRepo = mock(SkuInventoryRepository.class);
        CouponService couponService = mock(CouponService.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        PaymentTransactionRepository txnRepo = mock(PaymentTransactionRepository.class);
        PaymentGatewayRegistry registry = mock(PaymentGatewayRegistry.class);
        when(txnRepo.findTopByOrderIdOrderByCreatedAtDesc(any())).thenReturn(Optional.empty());

        SkuLockService lockService = mock(SkuLockService.class);
        when(lockService.acquireSortedLocks(any())).thenReturn(() -> {});

        OrderService orderService = new OrderService(
                orderRepo, itemRepo, historyRepo, inventoryRepo, lockService, couponService, txnRepo, registry, publisher
        );

        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Order order = new Order();
        order.setId(orderId);
        order.setUserId(userId);
        order.setOrderNumber("ZYN-2026-999999");
        order.setStatus(OrderStatus.PENDING_CONFIRMATION);
        order.setFulfillmentType(FulfillmentType.STORE_PICKUP);
        order.setPaymentMethod(PaymentMethod.COD);
        order.setPaymentStatus(PaymentStatus.PENDING);

        OrderItem item = new OrderItem();
        item.setOrderId(orderId);
        item.setProductId(productId);
        item.setSku("SKU-RESTORE");
        item.setQuantity(2);
        item.setTitleEn("Headset");
        item.setTitleAr("سماعة");

        when(orderRepo.findByIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(orderRepo.findById(orderId)).thenReturn(Optional.of(order));
        when(orderRepo.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(itemRepo.findByOrderId(orderId)).thenReturn(List.of(item));
        when(historyRepo.findByOrderIdOrderByCreatedAtAsc(orderId)).thenReturn(List.of());

        var result = orderService.cancelMyOrder(userId, orderId, "Changed my mind", "en");

        assertEquals(OrderStatus.CANCELLED, result.status());
        verify(inventoryRepo).incrementAvailableQty("SKU-RESTORE", 2);
        verify(couponService).releaseRedemptionsForOrder(orderId);
    }

    @Test
    void adminCannotForceConfirmAwaitingOrExpiredOrders() {
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderService orderService = new OrderService(
                orderRepo,
                mock(OrderItemRepository.class),
                mock(OrderStatusHistoryRepository.class),
                mock(SkuInventoryRepository.class),
                mock(SkuLockService.class),
                mock(CouponService.class),
                mock(PaymentTransactionRepository.class),
                mock(PaymentGatewayRegistry.class),
                mock(ApplicationEventPublisher.class)
        );
        UUID orderId = UUID.randomUUID();
        Order awaiting = new Order();
        awaiting.setId(orderId);
        awaiting.setStatus(OrderStatus.AWAITING_PAYMENT);
        when(orderRepo.findById(orderId)).thenReturn(Optional.of(awaiting));

        AppException ex1 = assertThrows(AppException.class,
                () -> orderService.updateOrderStatusAdmin(orderId, OrderStatus.CONFIRMED, "manual", UUID.randomUUID(), "SUPER_ADMIN", "en"));
        assertEquals("INVALID_ORDER_TRANSITION", ex1.getErrorCode());

        Order expired = new Order();
        expired.setId(orderId);
        expired.setStatus(OrderStatus.PAYMENT_EXPIRED);
        when(orderRepo.findById(orderId)).thenReturn(Optional.of(expired));

        AppException ex2 = assertThrows(AppException.class,
                () -> orderService.updateOrderStatusAdmin(orderId, OrderStatus.CONFIRMED, "manual", UUID.randomUUID(), "SUPER_ADMIN", "en"));
        assertEquals("INVALID_ORDER_TRANSITION", ex2.getErrorCode());
    }
}
