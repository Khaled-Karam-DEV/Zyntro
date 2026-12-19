package com.zyntro.api.payment.service;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.payment.domain.PaymentProviderCode;
import com.zyntro.api.payment.domain.PaymentTransaction;
import com.zyntro.api.payment.domain.PaymentTransactionStatus;
import com.zyntro.api.payment.dto.PaymentDtos.ActivePaymentSessionDto;
import com.zyntro.api.payment.dto.PaymentDtos.OrderInstallmentSnapshotDto;
import com.zyntro.api.payment.dto.PaymentDtos.OrderPaymentStatusDto;
import com.zyntro.api.payment.dto.PaymentDtos.SandboxCompleteResponseDto;
import com.zyntro.api.payment.dto.PaymentDtos.SandboxSessionDetailDto;
import com.zyntro.api.payment.gateway.PaymentGatewayProvider;
import com.zyntro.api.payment.gateway.PaymentGatewayProvider.PaymentSessionResult;
import com.zyntro.api.payment.gateway.PaymentGatewayRegistry;
import com.zyntro.api.payment.gateway.SandboxPaymentGatewayProvider;
import com.zyntro.api.payment.gateway.SandboxPaymentGatewayProvider.SignedSandboxWebhook;
import com.zyntro.api.payment.repository.PaymentTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentSessionService {

    private final PaymentGatewayRegistry gatewayRegistry;
    private final SandboxPaymentGatewayProvider sandboxProvider;
    private final PaymentTransactionRepository transactionRepository;
    private final PaymentWebhookService webhookService;
    private final OrderRepository orderRepository;

    @Transactional
    public ActivePaymentSessionDto createSessionForOrder(Order order, String rawClientPlatform) {
        String platform = normalizePlatform(rawClientPlatform);
        PaymentGatewayProvider provider = gatewayRegistry.activeProvider();
        Instant expiresAt = order.getReservationExpiresAt() != null
                ? order.getReservationExpiresAt()
                : Instant.now().plusSeconds(900);

        PaymentTransaction txn = new PaymentTransaction();
        txn.setOrderId(order.getId());
        txn.setUserId(order.getUserId());
        txn.setProvider(provider.providerCode());
        txn.setPaymentMethod(order.getPaymentMethod());
        txn.setInstallmentPlanCode(order.getInstallmentPlanCode());
        txn.setTenureMonths(order.getInstallmentTenureMonths());
        txn.setStatus(PaymentTransactionStatus.INITIATED);
        txn.setAmount(order.getGrandTotal());
        txn.setAmountCents(order.getGrandTotal().movePointRight(2).longValueExact());
        txn.setCurrency(order.getCurrency() == null ? "EGP" : order.getCurrency());
        txn.setClientPlatform(platform);
        txn.setExpiresAt(expiresAt);

        PaymentSessionResult sessionResult = provider.createPaymentSession(order, txn, platform, expiresAt);
        txn.setProviderSessionId(sessionResult.sessionId());
        txn.setCheckoutUrl(sessionResult.checkoutUrl());

        order.setPaymentProvider(provider.providerCode().name());
        orderRepository.save(order);

        PaymentTransaction saved = transactionRepository.saveAndFlush(txn);
        return ActivePaymentSessionDto.fromTransaction(saved);
    }

    @Transactional(readOnly = true)
    public Optional<ActivePaymentSessionDto> findLatestSessionDto(UUID orderId) {
        return transactionRepository.findTopByOrderIdOrderByCreatedAtDesc(orderId)
                .map(ActivePaymentSessionDto::fromTransaction);
    }

    @Transactional
    public ActivePaymentSessionDto retryPaymentForOrder(UUID userId, UUID orderId, String clientPlatform) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found.", HttpStatus.NOT_FOUND));

        if (order.getPaymentMethod() == PaymentMethod.COD) {
            throw new AppException("ORDER_NOT_AWAITING_PAYMENT", "Cash on Delivery orders do not require online payment.", HttpStatus.CONFLICT);
        }
        if (order.getStatus() == OrderStatus.PAYMENT_EXPIRED) {
            throw new AppException("PAYMENT_RESERVATION_EXPIRED", "Payment reservation has expired. Please place a new order.", HttpStatus.CONFLICT);
        }
        if (order.getStatus() != OrderStatus.AWAITING_PAYMENT) {
            throw new AppException("ORDER_NOT_AWAITING_PAYMENT", "This order is not awaiting payment.", HttpStatus.CONFLICT);
        }
        if (order.getReservationExpiresAt() != null && !order.getReservationExpiresAt().isAfter(Instant.now())) {
            throw new AppException("PAYMENT_RESERVATION_EXPIRED", "Payment reservation has expired. Please place a new order.", HttpStatus.CONFLICT);
        }

        // Expire any previously open INITIATED attempts on this order before issuing a fresh session
        var openAttempts = transactionRepository.findByOrderIdAndStatus(order.getId(), PaymentTransactionStatus.INITIATED);
        Instant now = Instant.now();
        for (PaymentTransaction attempt : openAttempts) {
            attempt.setStatus(PaymentTransactionStatus.EXPIRED);
            attempt.setCompletedAt(now);
        }
        if (!openAttempts.isEmpty()) {
            transactionRepository.saveAll(openAttempts);
        }

        order.setPaymentStatus(PaymentStatus.PENDING);
        orderRepository.save(order);
        return createSessionForOrder(order, clientPlatform);
    }

    @Transactional(readOnly = true)
    public OrderPaymentStatusDto getOrderPaymentStatus(UUID userId, UUID orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found.", HttpStatus.NOT_FOUND));
        PaymentTransaction latest = transactionRepository.findTopByOrderIdOrderByCreatedAtDesc(order.getId()).orElse(null);
        boolean canRetry = order.getStatus() == OrderStatus.AWAITING_PAYMENT
                && order.getReservationExpiresAt() != null
                && order.getReservationExpiresAt().isAfter(Instant.now());
        String failureMsg = (latest != null && latest.getStatus() == PaymentTransactionStatus.FAILED)
                ? latest.getFailureMessage()
                : null;
        return new OrderPaymentStatusDto(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getPaymentStatus(),
                order.getPaymentProvider(),
                order.getGrandTotal(),
                order.getCurrency(),
                order.getReservationExpiresAt(),
                order.getPaidAt(),
                canRetry,
                failureMsg,
                OrderInstallmentSnapshotDto.fromOrder(order)
        );
    }

    @Transactional(readOnly = true)
    public SandboxSessionDetailDto getSandboxSession(UUID userId, String sessionId) {
        sandboxProvider.ensureSandboxEnabled();
        PaymentTransaction txn = transactionRepository.findByProviderSessionIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new AppException("PAYMENT_SESSION_NOT_FOUND", "Payment session not found.", HttpStatus.NOT_FOUND));
        if (txn.getProvider() != PaymentProviderCode.SANDBOX) {
            throw new AppException("PAYMENT_SESSION_NOT_FOUND", "Sandbox session not found.", HttpStatus.NOT_FOUND);
        }
        Order order = orderRepository.findByIdAndUserId(txn.getOrderId(), userId)
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found.", HttpStatus.NOT_FOUND));
        return new SandboxSessionDetailDto(
                txn.getProviderSessionId(),
                order.getId(),
                order.getOrderNumber(),
                order.getPaymentMethod(),
                order.getInstallmentProviderName(),
                order.getInstallmentTenureMonths(),
                order.getInstallmentMonthlyAmount(),
                txn.getAmount(),
                txn.getCurrency(),
                txn.getStatus(),
                txn.getExpiresAt(),
                buildReturnUrl(order.getId())
        );
    }

    @Transactional
    public SandboxCompleteResponseDto completeSandboxSession(
            UUID userId,
            String sessionId,
            boolean success,
            String failureReason,
            String clientIp
    ) {
        sandboxProvider.ensureSandboxEnabled();
        PaymentTransaction txn = transactionRepository.findByProviderSessionIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new AppException("PAYMENT_SESSION_NOT_FOUND", "Payment session not found.", HttpStatus.NOT_FOUND));
        if (txn.getProvider() != PaymentProviderCode.SANDBOX) {
            throw new AppException("PAYMENT_SESSION_NOT_FOUND", "Sandbox session not found.", HttpStatus.NOT_FOUND);
        }
        Order order = orderRepository.findByIdAndUserId(txn.getOrderId(), userId)
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found.", HttpStatus.NOT_FOUND));

        if (order.getStatus() == OrderStatus.PAYMENT_EXPIRED
                || (order.getStatus() == OrderStatus.AWAITING_PAYMENT
                && order.getReservationExpiresAt() != null
                && !order.getReservationExpiresAt().isAfter(Instant.now()))) {
            throw new AppException("PAYMENT_RESERVATION_EXPIRED", "Payment reservation has expired.", HttpStatus.CONFLICT);
        }
        if (txn.getStatus() != PaymentTransactionStatus.INITIATED) {
            return new SandboxCompleteResponseDto(
                    txn.getProviderSessionId(),
                    order.getId(),
                    txn.getStatus(),
                    order.getStatus(),
                    order.getPaymentStatus(),
                    buildReturnUrl(order.getId())
            );
        }

        SignedSandboxWebhook signed = sandboxProvider.buildSignedWebhook(txn, success, failureReason);
        webhookService.processWebhook(
                "sandbox",
                signed.rawBody(),
                Map.of(
                        SandboxPaymentGatewayProvider.SIGNATURE_HEADER, signed.signatureHex(),
                        SandboxPaymentGatewayProvider.TIMESTAMP_HEADER, signed.timestampEpochSeconds()
                ),
                Map.of(),
                clientIp
        );

        PaymentTransaction refreshedTxn = transactionRepository.findById(txn.getId()).orElse(txn);
        Order refreshedOrder = orderRepository.findById(order.getId()).orElse(order);
        return new SandboxCompleteResponseDto(
                refreshedTxn.getProviderSessionId(),
                refreshedOrder.getId(),
                refreshedTxn.getStatus(),
                refreshedOrder.getStatus(),
                refreshedOrder.getPaymentStatus(),
                buildReturnUrl(refreshedOrder.getId())
        );
    }

    private static String normalizePlatform(String raw) {
        if (raw == null || raw.isBlank()) {
            return "WEB";
        }
        return "MOBILE".equalsIgnoreCase(raw.trim()) ? "MOBILE" : "WEB";
    }

    private static String buildReturnUrl(UUID orderId) {
        return "/checkout/payment-result?orderId=" + orderId.toString().toLowerCase(Locale.ROOT);
    }
}
