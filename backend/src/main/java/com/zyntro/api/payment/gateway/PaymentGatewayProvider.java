package com.zyntro.api.payment.gateway;

import com.zyntro.api.order.domain.Order;
import com.zyntro.api.payment.domain.PaymentProviderCode;
import com.zyntro.api.payment.domain.PaymentTransaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public interface PaymentGatewayProvider {

    PaymentProviderCode providerCode();

    PaymentSessionResult createPaymentSession(
            Order order,
            PaymentTransaction transaction,
            String clientPlatform,
            Instant expiresAt
    );

    VerifiedWebhookEvent verifyAndParseWebhook(
            String rawBody,
            Map<String, String> headers,
            Map<String, String> queryParams
    );

    RefundResult refund(PaymentTransaction transaction, BigDecimal amount, String reason);

    record PaymentSessionResult(
            String sessionId,
            String checkoutUrl
    ) {
    }

    record VerifiedWebhookEvent(
            String eventId,
            String eventType,
            String sessionId,
            String providerTransactionId,
            UUID orderId,
            long amountCents,
            String currency,
            boolean success,
            String failureCode,
            String failureMessage
    ) {
    }

    record RefundResult(
            boolean refundedImmediately,
            String providerRefundId,
            String message
    ) {
    }
}
