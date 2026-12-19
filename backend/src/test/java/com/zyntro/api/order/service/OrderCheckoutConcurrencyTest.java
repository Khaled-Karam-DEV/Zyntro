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
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryZoneDto;
import com.zyntro.api.delivery.service.DeliveryEstimatorService.CartDeliveryEstimate;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.order.config.CheckoutProperties;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.dto.OrderDtos.CheckoutRequest;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.service.InstallmentCalculatorService;
import com.zyntro.api.payment.service.PaymentSessionService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.user.domain.Address;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderCheckoutConcurrencyTest {

    @Test
    void tenSimultaneousCheckoutsForLastUnitAllowExactlyOneOrder() throws Exception {
        CartService cartService = mock(CartService.class);
        SkuLockService lockService = skus -> () -> {};
        SkuInventoryRepository inventoryRepo = mock(SkuInventoryRepository.class);
        CouponService couponService = mock(CouponService.class);
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository orderItemRepo = mock(OrderItemRepository.class);
        OrderStatusHistoryRepository historyRepo = mock(OrderStatusHistoryRepository.class);
        AddressRepository addressRepo = mock(AddressRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        CheckoutProperties props = new CheckoutProperties(
                new CheckoutProperties.Cod(false, new BigDecimal("150000.00"))
        );

        PaymentProperties paymentProps = new PaymentProperties("sandbox", true, "", 15, 300, true, 60000, 1800, true, null);
        OrderCheckoutService service = new OrderCheckoutService(
                cartService, lockService, inventoryRepo, couponService,
                orderRepo, orderItemRepo, historyRepo, addressRepo,
                userRepo, props, paymentProps,
                mock(InstallmentCalculatorService.class),
                mock(PaymentSessionService.class),
                publisher
        );

        // Simulate atomic PostgreSQL conditional UPDATE (available_qty = 1)
        AtomicInteger availableStock = new AtomicInteger(1);
        when(inventoryRepo.decrementAvailableQty(eq("SKU-LAST-1"), eq(1))).thenAnswer(inv -> {
            while (true) {
                int current = availableStock.get();
                if (current < 1) {
                    return 0;
                }
                if (availableStock.compareAndSet(current, current - 1)) {
                    return 1;
                }
            }
        });

        UUID productId = UUID.randomUUID();
        UUID zoneId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        ProductDocument product = ProductDocument.builder().id(productId.toString()).slug("iphone-16").nameEn("iPhone 16").nameAr("آيفون 16").build();
        ProductVariant variant = ProductVariant.builder().sku("SKU-LAST-1").labelEn("256GB").labelAr("256GB").price(new BigDecimal("45000.00")).build();
        CartItemDto itemDto = new CartItemDto(
                productId, "iphone-16", "SKU-LAST-1", "iPhone 16", "256GB", null,
                "Apple", "apple", "smartphones", new BigDecimal("45000.00"), null,
                1, 1, new BigDecimal("45000.00"), true, true, false
        );
        CartDto cartDto = new CartDto(
                List.of(itemDto), 1, 1, new BigDecimal("45000.00"), null, null, BigDecimal.ZERO,
                FulfillmentType.HOME_DELIVERY, BigDecimal.ZERO, true, BigDecimal.ZERO,
                new BigDecimal("45000.00"), false, true, null, "Tomorrow", List.of()
        );
        DeliveryZoneDto zoneDto = new DeliveryZoneDto(
                zoneId, UUID.randomUUID(), "cairo", "Cairo", "cairo-nasr-city", "Nasr City",
                new BigDecimal("60.00"), BigDecimal.ZERO, new BigDecimal("5000.00"),
                1, 2, 0, true, true, true, BigDecimal.valueOf(30.0), BigDecimal.valueOf(31.3)
        );
        CartDeliveryEstimate estimate = new CartDeliveryEstimate(
                FulfillmentType.HOME_DELIVERY, zoneDto, null, null, null, null,
                false, true, null, BigDecimal.ZERO, true, BigDecimal.ZERO, "Tomorrow", null, null
        );
        HydratedCart hydrated = new HydratedCart(
                cartDto,
                List.of(new HydratedCartLine(itemDto, product, variant, new CategoryDocument(), Set.of(), new BrandDocument(), false)),
                null,
                estimate
        );

        when(cartService.hydrateForCheckout(any(), anyString(), any(), any(), any(), any())).thenReturn(hydrated);
        when(orderRepo.findByUserIdAndIdempotencyKey(any(), anyString())).thenReturn(Optional.empty());
        when(orderRepo.saveAndFlush(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(UUID.randomUUID());
            return o;
        });
        when(userRepo.findByIdAndDeletedFalse(any())).thenAnswer(inv -> {
            User u = new User();
            u.setId(inv.getArgument(0));
            u.setEmail("buyer@zyntro.local");
            u.setFullName("Buyer");
            return Optional.of(u);
        });
        when(addressRepo.findByIdAndUserId(eq(addressId), any())).thenAnswer(inv -> {
            Address a = new Address();
            a.setId(addressId);
            a.setUserId(inv.getArgument(1));
            a.setZoneId(zoneId);
            a.setRecipientName("Buyer");
            a.setPhone("+201000000000");
            a.setGovernorate("Cairo");
            a.setCity("Cairo");
            a.setStreetAddress("10 Abbas El Akkad");
            return Optional.of(a);
        });

        int threads = 10;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    CheckoutRequest req = new CheckoutRequest(
                            FulfillmentType.HOME_DELIVERY,
                            addressId,
                            null,
                            PaymentMethod.COD,
                            null,
                            new BigDecimal("45000.00"),
                            "Order " + idx
                    );
                    service.checkoutCod(UUID.randomUUID(), "idem-" + idx, req, "en");
                    successes.incrementAndGet();
                } catch (AppException ex) {
                    if ("INSUFFICIENT_STOCK".equals(ex.getErrorCode())) {
                        conflicts.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await(5, TimeUnit.SECONDS);
        start.countDown();
        done.await(10, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertEquals(1, successes.get(), "Exactly one concurrent checkout must succeed for stock=1");
        assertEquals(9, conflicts.get(), "All other 9 checkouts must fail with INSUFFICIENT_STOCK");
        assertEquals(0, availableStock.get(), "Remaining stock must be exactly 0");
    }
}
