package com.zyntro.api.payment.service;

import com.zyntro.api.common.exception.AppException;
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
import com.zyntro.api.payment.domain.PaymentWebhookEvent;
import com.zyntro.api.payment.dto.PaymentDtos.WebhookAckDto;
import com.zyntro.api.payment.event.PaymentEvents.OrderPaidEvent;
import com.zyntro.api.payment.event.PaymentEvents.OrderPaidOutOfStockEvent;
import com.zyntro.api.payment.gateway.PaymentGatewayProvider;
import com.zyntro.api.payment.gateway.PaymentGatewayProvider.RefundResult;
import com.zyntro.api.payment.gateway.PaymentGatewayProvider.VerifiedWebhookEvent;
import com.zyntro.api.payment.gateway.PaymentGatewayRegistry;
import com.zyntro.api.payment.ratelimit.WebhookRateLimiter;
import com.zyntro.api.payment.repository.PaymentTransactionRepository;
import com.zyntro.api.payment.repository.PaymentWebhookEventRepository;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.observability.ZyntroMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentWebhookService {

    private final PaymentGatewayRegistry gatewayRegistry;
    private final WebhookRateLimiter webhookRateLimiter;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final SkuLockService skuLockService;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private ZyntroMetrics zyntroMetrics;

    @Autowired(required = false)
    void setZyntroMetrics(ZyntroMetrics zyntroMetrics) {
        this.zyntroMetrics = zyntroMetrics;
    }

    @Transactional
    public WebhookAckDto processWebhook(
            String providerParam,
            String rawBody,
            Map<String, String> headers,
            Map<String, String> queryParams,
            String clientIp
    ) {
        webhookRateLimiter.checkAndConsume(clientIp);
        PaymentGatewayProvider provider = gatewayRegistry.requireProvider(providerParam);
        VerifiedWebhookEvent event;
        try {
            event = provider.verifyAndParseWebhook(rawBody, headers, queryParams);
        } catch (AppException ex) {
            if (zyntroMetrics != null && "INVALID_WEBHOOK_SIGNATURE".equals(ex.getErrorCode())) {
                zyntroMetrics.recordPaymentWebhook(providerParam, "invalid_signature");
            }
            throw ex;
        }
        String providerName = provider.providerCode().name();
        String payloadHash = sha256Hex(rawBody == null ? "" : rawBody);

        if (webhookEventRepository.existsByProviderAndProviderEventId(providerName, event.eventId())) {
            if (zyntroMetrics != null) {
                zyntroMetrics.recordPaymentWebhook(providerName, "duplicate");
            }
            return new WebhookAckDto(true, "DUPLICATE_IGNORED");
        }

        PaymentTransaction txn = findTransaction(event);
        if (txn == null) {
            saveWebhookEvent(providerName, event.eventId(), event.orderId(), null, event.eventType(),
                    true, "IGNORED_UNKNOWN_TXN", payloadHash);
            return new WebhookAckDto(true, "IGNORED");
        }

        Order order = orderRepository.findById(txn.getOrderId())
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found for payment webhook.", HttpStatus.NOT_FOUND));

        long expectedCents = order.getGrandTotal().movePointRight(2).longValueExact();
        if (event.amountCents() != expectedCents || !"EGP".equalsIgnoreCase(event.currency())) {
            log.warn("Payment amount/currency mismatch on order {}: expected {} EGP, got {} {}",
                    order.getOrderNumber(), expectedCents, event.amountCents(), event.currency());
            throw new AppException(
                    "PAYMENT_AMOUNT_MISMATCH",
                    "Payment amount or currency does not match order total.",
                    HttpStatus.BAD_REQUEST
            );
        }

        String outcome;
        try {
            saveWebhookEvent(providerName, event.eventId(), order.getId(), txn.getId(),
                    event.eventType(), true, event.success() ? "PROCESSED" : "RECORDED_FAILURE", payloadHash);
        } catch (DataIntegrityViolationException ex) {
            if (zyntroMetrics != null) {
                zyntroMetrics.recordPaymentWebhook(providerName, "duplicate");
            }
            return new WebhookAckDto(true, "DUPLICATE_IGNORED");
        }

        outcome = applyWebhookStateTransition(provider, order, txn, event);
        if (zyntroMetrics != null) {
            zyntroMetrics.recordPaymentWebhook(providerName, "processed");
        }
        return new WebhookAckDto(true, outcome);
    }

    private String applyWebhookStateTransition(
            PaymentGatewayProvider provider,
            Order order,
            PaymentTransaction txn,
            VerifiedWebhookEvent event
    ) {
        Instant now = Instant.now();
        if (event.providerTransactionId() != null && !event.providerTransactionId().isBlank()) {
            txn.setProviderTransactionId(event.providerTransactionId());
        }

        if (!event.success()) {
            txn.setStatus(PaymentTransactionStatus.FAILED);
            txn.setFailureCode(event.failureCode());
            txn.setFailureMessage(truncate(event.failureMessage(), 300));
            txn.setCompletedAt(now);
            transactionRepository.save(txn);

            if (order.getStatus() == OrderStatus.AWAITING_PAYMENT) {
                order.setPaymentStatus(PaymentStatus.FAILED);
                orderRepository.save(order);
                recordHistory(order.getId(), OrderStatus.AWAITING_PAYMENT, OrderStatus.AWAITING_PAYMENT,
                        "Payment attempt failed: " + (event.failureMessage() != null ? event.failureMessage() : "Declined"),
                        provider.providerCode().name());
            }
            return "FAILED_RECORDED";
        }

        // Success path
        txn.setStatus(PaymentTransactionStatus.SUCCEEDED);
        txn.setFailureCode(null);
        txn.setFailureMessage(null);
        txn.setCompletedAt(now);
        transactionRepository.save(txn);

        OrderStatus current = order.getStatus();
        if (current == OrderStatus.CONFIRMED || current == OrderStatus.PROCESSING
                || current == OrderStatus.SHIPPED || current == OrderStatus.DELIVERED) {
            return "ALREADY_PROCESSED";
        }

        List<OrderItem> items = orderItemRepository.findByOrderId(order.getId()).stream()
                .sorted(Comparator.comparing(OrderItem::getSku))
                .toList();
        List<String> sortedSkus = items.stream().map(OrderItem::getSku).toList();

        try (LockHandle ignored = skuLockService.acquireSortedLocks(sortedSkus)) {
            Order fresh = orderRepository.findById(order.getId()).orElse(order);
            OrderStatus lockedStatus = fresh.getStatus();
            if (lockedStatus == OrderStatus.CONFIRMED || lockedStatus == OrderStatus.PROCESSING
                    || lockedStatus == OrderStatus.SHIPPED || lockedStatus == OrderStatus.DELIVERED) {
                return "ALREADY_PROCESSED";
            }

            if (lockedStatus == OrderStatus.AWAITING_PAYMENT) {
                Set<UUID> productIds = new HashSet<>();
                for (OrderItem item : items) {
                    skuInventoryRepository.finalizeReservedQty(item.getSku(), item.getQuantity());
                    productIds.add(item.getProductId());
                }
                fresh.setStatus(OrderStatus.CONFIRMED);
                fresh.setPaymentStatus(PaymentStatus.PAID);
                fresh.setPaidAt(now);
                orderRepository.save(fresh);
                recordHistory(fresh.getId(), lockedStatus, OrderStatus.CONFIRMED,
                        "Payment verified via " + provider.providerCode().name() + ".", provider.providerCode().name());
                publishPaidEvent(fresh, items, false);
                eventPublisher.publishEvent(new SkuInventoryChangedEvent(productIds));
                return "PROCESSED";
            }

            if (lockedStatus == OrderStatus.PAYMENT_EXPIRED) {
                return handleLatePaidAfterExpiry(provider, fresh, txn, items, now);
            }

            if (lockedStatus == OrderStatus.CANCELLED) {
                RefundResult refund = provider.refund(txn, fresh.getGrandTotal(), "Order cancelled before payment settlement.");
                fresh.setPaymentStatus(refund.refundedImmediately() ? PaymentStatus.REFUNDED : PaymentStatus.REFUND_REQUIRED);
                fresh.setPaidAt(now);
                orderRepository.save(fresh);
                recordHistory(fresh.getId(), lockedStatus, lockedStatus,
                        "Late payment received on cancelled order. " + refund.message(), provider.providerCode().name());
                return refund.refundedImmediately() ? "REFUNDED_CANCELLED_ORDER" : "REFUND_REQUIRED_CANCELLED_ORDER";
            }
        }
        return "PROCESSED";
    }

    private String handleLatePaidAfterExpiry(
            PaymentGatewayProvider provider,
            Order order,
            PaymentTransaction txn,
            List<OrderItem> sortedItems,
            Instant now
    ) {
        List<OrderItem> claimed = new ArrayList<>();
        Set<UUID> touchedProducts = new HashSet<>();
        boolean allClaimed = true;

        for (OrderItem item : sortedItems) {
            int updated = skuInventoryRepository.decrementAvailableQty(item.getSku(), item.getQuantity());
            if (updated == 0) {
                allClaimed = false;
                break;
            }
            claimed.add(item);
            touchedProducts.add(item.getProductId());
        }

        if (allClaimed) {
            order.setStatus(OrderStatus.CONFIRMED);
            order.setPaymentStatus(PaymentStatus.PAID);
            order.setPaidAt(now);
            orderRepository.save(order);
            recordHistory(order.getId(), OrderStatus.PAYMENT_EXPIRED, OrderStatus.CONFIRMED,
                    "LATE_PAID_CONFIRMED: Late payment succeeded and stock was reclaimed.", provider.providerCode().name());
            eventPublisher.publishEvent(new SkuInventoryChangedEvent(touchedProducts));
            publishPaidEvent(order, sortedItems, true);
            return "LATE_PAID_CONFIRMED";
        }

        // Roll back partial decrements so stock stays completely consistent
        for (OrderItem partial : claimed) {
            skuInventoryRepository.incrementAvailableQty(partial.getSku(), partial.getQuantity());
        }

        RefundResult refund = provider.refund(txn, order.getGrandTotal(), "Out of stock after reservation expiry.");
        order.setStatus(OrderStatus.PAID_OUT_OF_STOCK);
        order.setPaymentStatus(refund.refundedImmediately() ? PaymentStatus.REFUNDED : PaymentStatus.REFUND_REQUIRED);
        order.setPaidAt(now);
        orderRepository.save(order);
        recordHistory(order.getId(), OrderStatus.PAYMENT_EXPIRED, OrderStatus.PAID_OUT_OF_STOCK,
                "LATE_PAID_OUT_OF_STOCK: Item sold out after expiry. " + refund.message(), provider.providerCode().name());

        User user = userRepository.findById(order.getUserId()).orElse(null);
        if (user != null) {
            eventPublisher.publishEvent(new OrderPaidOutOfStockEvent(
                    order.getId(), order.getOrderNumber(), user.getId(), user.getEmail(), user.getFullName(),
                    order.getGrandTotal(), order.getCurrency(), refund.refundedImmediately()
            ));
        }
        return "LATE_PAID_OUT_OF_STOCK";
    }

    private void publishPaidEvent(Order order, List<OrderItem> items, boolean lateReclaimed) {
        User user = userRepository.findById(order.getUserId()).orElse(null);
        if (user == null) {
            return;
        }
        int totalQty = items.stream().mapToInt(OrderItem::getQuantity).sum();
        String methodLabel = order.getInstallmentProviderName() != null
                ? "Installment (" + order.getInstallmentProviderName() + " - " + order.getInstallmentTenureMonths() + "m)"
                : order.getPaymentMethod().name();
        eventPublisher.publishEvent(new OrderPaidEvent(
                order.getId(),
                order.getOrderNumber(),
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                order.getGrandTotal(),
                order.getCurrency(),
                totalQty,
                methodLabel,
                lateReclaimed
        ));
    }

    private PaymentTransaction findTransaction(VerifiedWebhookEvent event) {
        if (event.sessionId() != null && !event.sessionId().isBlank()) {
            var bySession = transactionRepository.findByProviderSessionId(event.sessionId());
            if (bySession.isPresent()) {
                return bySession.get();
            }
        }
        if (event.orderId() != null) {
            return transactionRepository.findTopByOrderIdOrderByCreatedAtDesc(event.orderId()).orElse(null);
        }
        return null;
    }

    private void saveWebhookEvent(
            String provider,
            String eventId,
            UUID orderId,
            UUID transactionId,
            String eventType,
            boolean signatureValid,
            String outcome,
            String payloadHash
    ) {
        PaymentWebhookEvent record = new PaymentWebhookEvent();
        record.setProvider(provider);
        record.setProviderEventId(eventId);
        record.setOrderId(orderId);
        record.setTransactionId(transactionId);
        record.setEventType(truncate(eventType, 64));
        record.setSignatureValid(signatureValid);
        record.setProcessingOutcome(truncate(outcome, 48));
        record.setPayloadHash(payloadHash);
        webhookEventRepository.saveAndFlush(record);
    }

    private void recordHistory(UUID orderId, OrderStatus from, OrderStatus to, String note, String role) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrderId(orderId);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setNote(truncate(note, 300));
        h.setChangedByRole(truncate(role, 32));
        historyRepository.save(h);
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
