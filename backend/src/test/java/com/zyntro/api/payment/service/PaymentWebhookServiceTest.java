package com.zyntro.api.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderItem;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.domain.PaymentProviderCode;
import com.zyntro.api.payment.domain.PaymentTransaction;
import com.zyntro.api.payment.domain.PaymentTransactionStatus;
import com.zyntro.api.payment.dto.PaymentDtos.WebhookAckDto;
import com.zyntro.api.payment.event.PaymentEvents.OrderPaidEvent;
import com.zyntro.api.payment.event.PaymentEvents.OrderPaidOutOfStockEvent;
import com.zyntro.api.payment.gateway.PaymentGatewayRegistry;
import com.zyntro.api.payment.gateway.PaymobPaymentGatewayProvider;
import com.zyntro.api.payment.gateway.SandboxPaymentGatewayProvider;
import com.zyntro.api.payment.gateway.SandboxPaymentGatewayProvider.SignedSandboxWebhook;
import com.zyntro.api.payment.ratelimit.WebhookRateLimiter;
import com.zyntro.api.payment.repository.PaymentTransactionRepository;
import com.zyntro.api.payment.repository.PaymentWebhookEventRepository;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentWebhookServiceTest {

    private static final String TEST_SANDBOX_KEY = "unit-test-hmac-key";
    private static final String TEST_PAYMOB_KEY = "unit-test-paymob-hmac-key";

    private ObjectMapper objectMapper;
    private SandboxPaymentGatewayProvider sandboxProvider;
    private PaymobPaymentGatewayProvider paymobProvider;
    private PaymentWebhookEventRepository webhookEventRepo;
    private PaymentTransactionRepository txnRepo;
    private OrderRepository orderRepo;
    private OrderItemRepository itemRepo;
    private OrderStatusHistoryRepository historyRepo;
    private SkuInventoryRepository invRepo;
    private UserRepository userRepo;
    private ApplicationEventPublisher eventPublisher;
    private PaymentWebhookService service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        PaymentProperties props = new PaymentProperties(
                "sandbox", true, TEST_SANDBOX_KEY, 15, 300, true, 60000, 1800, true,
                new PaymentProperties.Paymob("https://accept.paymob.com", "", "", "", TEST_PAYMOB_KEY, 1, 2)
        );
        sandboxProvider = new SandboxPaymentGatewayProvider(props, objectMapper);
        paymobProvider = new PaymobPaymentGatewayProvider(props, objectMapper);
        PaymentGatewayRegistry registry = new PaymentGatewayRegistry(props, List.of(sandboxProvider, paymobProvider));
        WebhookRateLimiter rateLimiter = mock(WebhookRateLimiter.class);
        webhookEventRepo = mock(PaymentWebhookEventRepository.class);
        txnRepo = mock(PaymentTransactionRepository.class);
        orderRepo = mock(OrderRepository.class);
        itemRepo = mock(OrderItemRepository.class);
        historyRepo = mock(OrderStatusHistoryRepository.class);
        invRepo = mock(SkuInventoryRepository.class);
        SkuLockService lockService = skus -> () -> {};
        userRepo = mock(UserRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);

        service = new PaymentWebhookService(
                registry, rateLimiter, webhookEventRepo, txnRepo,
                orderRepo, itemRepo, historyRepo, invRepo, lockService, userRepo, eventPublisher
        );
    }

    @Test
    void tamperedHmacSignatureThrows401() {
        PaymentTransaction txn = buildTxn(UUID.randomUUID(), UUID.randomUUID(), "sbx_sess_1", 100000L);
        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, true, null);

        AppException ex = assertThrows(AppException.class, () -> service.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, "deadbeef0000",
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                "127.0.0.1"
        ));
        assertEquals("INVALID_WEBHOOK_SIGNATURE", ex.getErrorCode());
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    void staleTimestampOutsideSkewWindowThrows401() {
        PaymentTransaction txn = buildTxn(UUID.randomUUID(), UUID.randomUUID(), "sbx_sess_2", 100000L);
        String rawBody = "{\"eventId\":\"evt-stale\",\"amountCents\":100000,\"currency\":\"EGP\",\"success\":true}";
        String staleTs = String.valueOf(Instant.now().getEpochSecond() - 600);
        String sig = sandboxProvider.computeSignatureHex(staleTs, rawBody);

        AppException ex = assertThrows(AppException.class, () -> service.processWebhook(
                "sandbox",
                rawBody,
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, sig,
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, staleTs
                ),
                Map.of(),
                "127.0.0.1"
        ));
        assertEquals("INVALID_WEBHOOK_SIGNATURE", ex.getErrorCode());
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    void paymobTamperedHmacThrows401AndValidHmacSucceeds() throws Exception {
        String body = """
                {
                  "obj": {
                    "id": 998877,
                    "pending": false,
                    "amount_cents": 50000,
                    "success": true,
                    "is_auth": false,
                    "is_capture": true,
                    "is_standalone_payment": true,
                    "is_voided": false,
                    "is_refunded": false,
                    "is_3d_secure": true,
                    "integration_id": 123,
                    "created_at": "2026-12-20T01:00:00Z",
                    "currency": "EGP",
                    "error_occured": false,
                    "has_parent_transaction": false,
                    "owner": 555,
                    "order": { "id": 777, "merchant_order_id": "pm_int_1" },
                    "source_data": { "pan": "1234", "sub_type": "MasterCard", "type": "card" }
                  }
                }
                """;
        var obj = objectMapper.readTree(body).get("obj");
        String canonical = PaymobPaymentGatewayProvider.buildPaymobCanonicalString(obj);
        String validHmac = PaymobPaymentGatewayProvider.computeHmacSha512Hex(TEST_PAYMOB_KEY, canonical);

        AppException bad = assertThrows(AppException.class, () -> service.processWebhook(
                "paymob", body, Map.of(), Map.of("hmac", "0000"), "127.0.0.1"
        ));
        assertEquals("INVALID_WEBHOOK_SIGNATURE", bad.getErrorCode());

        var parsed = paymobProvider.verifyAndParseWebhook(body, Map.of(), Map.of("hmac", validHmac));
        assertTrue(parsed.success());
        assertEquals(50000L, parsed.amountCents());
        assertEquals("EGP", parsed.currency());
    }

    @Test
    void duplicateWebhookEventReturnsDuplicateIgnored() {
        UUID orderId = UUID.randomUUID();
        PaymentTransaction txn = buildTxn(orderId, UUID.randomUUID(), "sbx_sess_dup", 150000L);
        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, true, null);
        when(webhookEventRepo.existsByProviderAndProviderEventId(any(), any())).thenReturn(true);

        WebhookAckDto ack = service.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, signed.signatureHex(),
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                "127.0.0.1"
        );
        assertTrue(ack.received());
        assertEquals("DUPLICATE_IGNORED", ack.outcome());
        verify(orderRepo, never()).save(any());
    }

    @Test
    void amountMismatchThrows400WithoutMutatingOrder() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        PaymentTransaction txn = buildTxn(orderId, userId, "sbx_sess_mismatch", 10000L); // 100.00 EGP
        Order order = buildOrder(orderId, userId, OrderStatus.AWAITING_PAYMENT, new BigDecimal("200.00")); // 200.00 EGP

        when(txnRepo.findByProviderSessionId("sbx_sess_mismatch")).thenReturn(Optional.of(txn));
        when(orderRepo.findById(orderId)).thenReturn(Optional.of(order));

        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, true, null);
        AppException ex = assertThrows(AppException.class, () -> service.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, signed.signatureHex(),
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                "127.0.0.1"
        ));
        assertEquals("PAYMENT_AMOUNT_MISMATCH", ex.getErrorCode());
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(orderRepo, never()).save(any());
    }

    @Test
    void awaitingPaymentSuccessFinalizesReservedStockAndConfirmsOrder() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        PaymentTransaction txn = buildTxn(orderId, userId, "sbx_sess_ok", 4599900L);
        Order order = buildOrder(orderId, userId, OrderStatus.AWAITING_PAYMENT, new BigDecimal("45999.00"));
        OrderItem item = buildItem(orderId, "SKU-1", 2);
        User user = buildUser(userId);

        when(txnRepo.findByProviderSessionId("sbx_sess_ok")).thenReturn(Optional.of(txn));
        when(orderRepo.findById(orderId)).thenReturn(Optional.of(order));
        when(itemRepo.findByOrderId(orderId)).thenReturn(List.of(item));
        when(userRepo.findById(userId)).thenReturn(Optional.of(user));

        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, true, null);
        WebhookAckDto ack = service.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, signed.signatureHex(),
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                "127.0.0.1"
        );

        assertEquals("PROCESSED", ack.outcome());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(PaymentTransactionStatus.SUCCEEDED, txn.getStatus());
        verify(invRepo).finalizeReservedQty("SKU-1", 2);
        verify(eventPublisher).publishEvent(any(OrderPaidEvent.class));
    }

    @Test
    void webhookRefetchesOrderInsideSkuLockWhenExpiredConcurrently() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        PaymentTransaction txn = buildTxn(orderId, userId, "sbx_sess_race", 50000L);
        Order awaiting = buildOrder(orderId, userId, OrderStatus.AWAITING_PAYMENT, new BigDecimal("500.00"));
        Order expiredInsideLock = buildOrder(orderId, userId, OrderStatus.PAYMENT_EXPIRED, new BigDecimal("500.00"));
        OrderItem item = buildItem(orderId, "SKU-RACE", 1);

        when(txnRepo.findByProviderSessionId("sbx_sess_race")).thenReturn(Optional.of(txn));
        // First read sees AWAITING_PAYMENT; re-read inside SKU lock sees PAYMENT_EXPIRED
        when(orderRepo.findById(orderId))
                .thenReturn(Optional.of(awaiting))
                .thenReturn(Optional.of(expiredInsideLock));
        when(itemRepo.findByOrderId(orderId)).thenReturn(List.of(item));
        when(invRepo.decrementAvailableQty("SKU-RACE", 1)).thenReturn(1);
        when(userRepo.findById(userId)).thenReturn(Optional.of(buildUser(userId)));

        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, true, null);
        WebhookAckDto ack = service.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, signed.signatureHex(),
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                "127.0.0.1"
        );

        assertEquals("LATE_PAID_CONFIRMED", ack.outcome());
        verify(invRepo, never()).finalizeReservedQty(any(), anyInt());
        verify(invRepo).decrementAvailableQty("SKU-RACE", 1);
    }

    @Test
    void paymobBlankTransactionIdIsRejectedWith400() throws Exception {
        String body = """
                {
                  "obj": {
                    "id": "",
                    "amount_cents": 50000,
                    "created_at": "2026-12-20T00:00:00Z",
                    "currency": "EGP",
                    "error_occured": false,
                    "has_parent_transaction": false,
                    "integration_id": 12345,
                    "is_3d_secure": true,
                    "is_auth": false,
                    "is_capture": false,
                    "is_refunded": false,
                    "is_standalone_payment": true,
                    "is_voided": false,
                    "order": { "id": 999, "merchant_order_id": "pm_int_test" },
                    "owner": 1,
                    "pending": false,
                    "source_data": { "pan": "2346", "sub_type": "MasterCard", "type": "card" },
                    "success": true
                  }
                }
                """;
        var obj = objectMapper.readTree(body).get("obj");
        String canonical = PaymobPaymentGatewayProvider.buildPaymobCanonicalString(obj);
        String validHmac = PaymobPaymentGatewayProvider.computeHmacSha512Hex(TEST_PAYMOB_KEY, canonical);

        AppException ex = assertThrows(AppException.class,
                () -> paymobProvider.verifyAndParseWebhook(body, Map.of(), Map.of("hmac", validHmac)));
        assertEquals("INVALID_WEBHOOK_PAYLOAD", ex.getErrorCode());
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void lateWebhookOnExpiredOrderReclaimsStockAndConfirmsWhenAvailable() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        PaymentTransaction txn = buildTxn(orderId, userId, "sbx_sess_late_ok", 2500000L);
        Order order = buildOrder(orderId, userId, OrderStatus.PAYMENT_EXPIRED, new BigDecimal("25000.00"));
        OrderItem item = buildItem(orderId, "SKU-LATE", 1);
        User user = buildUser(userId);

        when(txnRepo.findByProviderSessionId("sbx_sess_late_ok")).thenReturn(Optional.of(txn));
        when(orderRepo.findById(orderId)).thenReturn(Optional.of(order));
        when(itemRepo.findByOrderId(orderId)).thenReturn(List.of(item));
        when(invRepo.decrementAvailableQty("SKU-LATE", 1)).thenReturn(1);
        when(userRepo.findById(userId)).thenReturn(Optional.of(user));

        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, true, null);
        WebhookAckDto ack = service.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, signed.signatureHex(),
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                "127.0.0.1"
        );

        assertEquals("LATE_PAID_CONFIRMED", ack.outcome());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        verify(invRepo).decrementAvailableQty("SKU-LATE", 1);
        verify(eventPublisher).publishEvent(any(OrderPaidEvent.class));
    }

    @Test
    void lateWebhookOnExpiredOrderRollsBackPartialDecrementsAndMarksPaidOutOfStock() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        PaymentTransaction txn = buildTxn(orderId, userId, "sbx_sess_late_oos", 3500000L);
        Order order = buildOrder(orderId, userId, OrderStatus.PAYMENT_EXPIRED, new BigDecimal("35000.00"));
        OrderItem itemA = buildItem(orderId, "SKU-A", 1);
        OrderItem itemB = buildItem(orderId, "SKU-B", 2);
        User user = buildUser(userId);

        when(txnRepo.findByProviderSessionId("sbx_sess_late_oos")).thenReturn(Optional.of(txn));
        when(orderRepo.findById(orderId)).thenReturn(Optional.of(order));
        when(itemRepo.findByOrderId(orderId)).thenReturn(List.of(itemA, itemB));
        when(invRepo.decrementAvailableQty("SKU-A", 1)).thenReturn(1);
        when(invRepo.decrementAvailableQty("SKU-B", 2)).thenReturn(0); // Sold out!
        when(userRepo.findById(userId)).thenReturn(Optional.of(user));

        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, true, null);
        WebhookAckDto ack = service.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, signed.signatureHex(),
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                "127.0.0.1"
        );

        assertEquals("LATE_PAID_OUT_OF_STOCK", ack.outcome());
        assertEquals(OrderStatus.PAID_OUT_OF_STOCK, order.getStatus());
        assertEquals(PaymentStatus.REFUNDED, order.getPaymentStatus()); // Sandbox auto-refunds immediately
        verify(invRepo).incrementAvailableQty("SKU-A", 1); // Partial decrement rolled back!
        verify(invRepo, never()).incrementAvailableQty("SKU-B", 2);
        verify(eventPublisher).publishEvent(any(OrderPaidOutOfStockEvent.class));
    }

    private static PaymentTransaction buildTxn(UUID orderId, UUID userId, String sessionId, long amountCents) {
        PaymentTransaction txn = new PaymentTransaction();
        txn.setId(UUID.randomUUID());
        txn.setOrderId(orderId);
        txn.setUserId(userId);
        txn.setProvider(PaymentProviderCode.SANDBOX);
        txn.setPaymentMethod(PaymentMethod.CARD);
        txn.setStatus(PaymentTransactionStatus.INITIATED);
        txn.setProviderSessionId(sessionId);
        txn.setAmount(BigDecimal.valueOf(amountCents, 2));
        txn.setAmountCents(amountCents);
        txn.setCurrency("EGP");
        txn.setExpiresAt(Instant.now().plusSeconds(900));
        return txn;
    }

    private static Order buildOrder(UUID id, UUID userId, OrderStatus status, BigDecimal total) {
        Order o = new Order();
        o.setId(id);
        o.setUserId(userId);
        o.setOrderNumber("ZYN-2026-101010");
        o.setStatus(status);
        o.setPaymentMethod(PaymentMethod.CARD);
        o.setPaymentStatus(PaymentStatus.PENDING);
        o.setGrandTotal(total);
        o.setCurrency("EGP");
        return o;
    }

    private static OrderItem buildItem(UUID orderId, String sku, int qty) {
        OrderItem item = new OrderItem();
        item.setOrderId(orderId);
        item.setProductId(UUID.randomUUID());
        item.setSku(sku);
        item.setQuantity(qty);
        return item;
    }

    private static User buildUser(UUID userId) {
        User u = new User();
        u.setId(userId);
        u.setEmail("buyer@zyntro.local");
        u.setFullName("Ali Hassan");
        return u;
    }
}
