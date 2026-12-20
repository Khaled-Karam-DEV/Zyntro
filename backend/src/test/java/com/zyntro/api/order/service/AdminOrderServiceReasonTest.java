package com.zyntro.api.order.service;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import com.zyntro.api.payment.gateway.PaymentGatewayRegistry;
import com.zyntro.api.payment.repository.PaymentTransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOrderServiceReasonTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private OrderStatusHistoryRepository historyRepository;
    @Mock
    private SkuInventoryRepository skuInventoryRepository;
    @Mock
    private SkuLockService skuLockService;
    @Mock
    private CouponService couponService;
    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;
    @Mock
    private PaymentGatewayRegistry paymentGatewayRegistry;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OrderService orderService;

    @Test
    void adminCancellationRequiresNonBlankReasonNote() {
        UUID orderId = UUID.randomUUID();
        Order order = new Order();
        order.setId(orderId);
        order.setStatus(OrderStatus.CONFIRMED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.updateOrderStatusAdmin(
                orderId, OrderStatus.CANCELLED, "   ", UUID.randomUUID(), "SUPPORT", "en"
        ))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("REASON_REQUIRED");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }
}
