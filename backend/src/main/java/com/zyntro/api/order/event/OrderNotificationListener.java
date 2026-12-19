package com.zyntro.api.order.event;

import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.notification.service.NotificationDispatcher;
import com.zyntro.api.order.event.OrderEvents.OrderPlacedEvent;
import com.zyntro.api.payment.event.PaymentEvents.OrderCartClearEvent;
import com.zyntro.api.payment.event.PaymentEvents.OrderPaidEvent;
import com.zyntro.api.payment.event.PaymentEvents.OrderPaidOutOfStockEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNotificationListener {

    private final CartService cartService;
    private final NotificationDispatcher notificationDispatcher;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderPlaced(OrderPlacedEvent event) {
        if (event == null) {
            return;
        }
        try {
            cartService.clearUserCartAfterCheckout(event.userId());
        } catch (RuntimeException ex) {
            log.warn("Failed to clear Redis cart after order {}: {}", event.orderNumber(), ex.getMessage());
        }
        try {
            String formattedTotal = event.grandTotal().toPlainString() + " " + event.currency();
            notificationDispatcher.sendOrderConfirmationEmailAsync(
                    event.userEmail(),
                    event.userFullName(),
                    event.orderNumber(),
                    formattedTotal,
                    event.totalItems()
            );
        } catch (RuntimeException ex) {
            log.warn("Failed to dispatch order confirmation email for {}: {}", event.orderNumber(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderCartClear(OrderCartClearEvent event) {
        if (event == null) {
            return;
        }
        try {
            cartService.clearUserCartAfterCheckout(event.userId());
        } catch (RuntimeException ex) {
            log.warn("Failed to clear Redis cart after online order {}: {}", event.orderNumber(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderPaid(OrderPaidEvent event) {
        if (event == null) {
            return;
        }
        try {
            String formattedTotal = event.grandTotal().toPlainString() + " " + event.currency();
            notificationDispatcher.sendOrderPaidEmailAsync(
                    event.userEmail(),
                    event.userFullName(),
                    event.orderNumber(),
                    formattedTotal,
                    event.totalItems(),
                    event.paymentMethodLabel()
            );
        } catch (RuntimeException ex) {
            log.warn("Failed to dispatch paid confirmation email for {}: {}", event.orderNumber(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderPaidOutOfStock(OrderPaidOutOfStockEvent event) {
        if (event == null) {
            return;
        }
        try {
            String formattedTotal = event.grandTotal().toPlainString() + " " + event.currency();
            notificationDispatcher.sendOrderOutOfStockRefundEmailAsync(
                    event.userEmail(),
                    event.userFullName(),
                    event.orderNumber(),
                    formattedTotal,
                    event.refundedAutomatically()
            );
        } catch (RuntimeException ex) {
            log.warn("Failed to dispatch out-of-stock refund email for {}: {}", event.orderNumber(), ex.getMessage());
        }
    }
}
