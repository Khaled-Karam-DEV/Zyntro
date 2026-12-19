package com.zyntro.api.payment.service;

import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.lock.SkuLockService.LockHandle;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.SkuInventoryChangedEvent;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderItem;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.OrderStatusHistory;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import com.zyntro.api.payment.domain.PaymentTransaction;
import com.zyntro.api.payment.domain.PaymentTransactionStatus;
import com.zyntro.api.payment.repository.PaymentTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentExpiryService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final SkuLockService skuLockService;
    private final CouponService couponService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<UUID> findDueExpiredOrderIds(Instant now, int batchSize) {
        int clamped = Math.max(1, Math.min(batchSize, 100));
        return orderRepository.findExpiredAwaitingPayment(now, PageRequest.of(0, clamped)).stream()
                .map(Order::getId)
                .toList();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expireOrderById(UUID orderId, Instant now) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.AWAITING_PAYMENT) {
            return false;
        }
        if (order.getReservationExpiresAt() == null || order.getReservationExpiresAt().isAfter(now)) {
            return false;
        }

        List<OrderItem> items = orderItemRepository.findByOrderId(orderId).stream()
                .sorted(Comparator.comparing(OrderItem::getSku))
                .toList();
        List<String> sortedSkus = items.stream().map(OrderItem::getSku).toList();

        try (LockHandle ignored = skuLockService.acquireSortedLocks(sortedSkus)) {
            Order fresh = orderRepository.findById(orderId).orElse(null);
            if (fresh == null || fresh.getStatus() != OrderStatus.AWAITING_PAYMENT) {
                return false;
            }

            Set<UUID> touchedProductIds = new HashSet<>();
            for (OrderItem item : items) {
                skuInventoryRepository.releaseReservedQty(item.getSku(), item.getQuantity());
                touchedProductIds.add(item.getProductId());
            }
            couponService.releaseRedemptionsForOrder(fresh.getId());

            List<PaymentTransaction> initiatedTxns = transactionRepository.findByOrderIdAndStatus(
                    fresh.getId(), PaymentTransactionStatus.INITIATED
            );
            for (PaymentTransaction txn : initiatedTxns) {
                txn.setStatus(PaymentTransactionStatus.EXPIRED);
                txn.setCompletedAt(now);
            }
            if (!initiatedTxns.isEmpty()) {
                transactionRepository.saveAll(initiatedTxns);
            }

            fresh.setStatus(OrderStatus.PAYMENT_EXPIRED);
            fresh.setPaymentStatus(PaymentStatus.EXPIRED);
            orderRepository.save(fresh);

            OrderStatusHistory h = new OrderStatusHistory();
            h.setOrderId(fresh.getId());
            h.setFromStatus(OrderStatus.AWAITING_PAYMENT);
            h.setToStatus(OrderStatus.PAYMENT_EXPIRED);
            h.setNote("Payment reservation expired after timeout; stock and coupon released.");
            h.setChangedByRole("SYSTEM");
            historyRepository.save(h);

            if (!touchedProductIds.isEmpty()) {
                eventPublisher.publishEvent(new SkuInventoryChangedEvent(touchedProductIds));
            }
            log.info("Expired unpaid order {} and released {} item line(s).", fresh.getOrderNumber(), items.size());
            return true;
        }
    }
}
