package com.zyntro.api.payment.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.domain.PaymentProviderCode;
import com.zyntro.api.payment.domain.PaymentTransaction;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Local deterministic 3DS/BNPL simulator gateway ($0 offline testing).
 * Uses real HMAC-SHA256 signing and constant-time verification server-side so no secret
 * ever leaves the backend process.
 */
@Component
public class SandboxPaymentGatewayProvider implements PaymentGatewayProvider {

    public static final String SIGNATURE_HEADER = "X-Zyntro-Signature";
    public static final String TIMESTAMP_HEADER = "X-Zyntro-Timestamp";
    private static final String HMAC_ALG = "HmacSHA256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaymentProperties properties;
    private final ObjectMapper objectMapper;
    private final String signingSecret;

    public SandboxPaymentGatewayProvider(PaymentProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        String configured = properties.sandboxWebhookSecret();
        if (configured != null && !configured.isBlank()) {
            this.signingSecret = configured.trim();
        } else {
            byte[] randomBytes = new byte[32];
            RANDOM.nextBytes(randomBytes);
            this.signingSecret = HexFormat.of().formatHex(randomBytes);
        }
    }

    @Override
    public PaymentProviderCode providerCode() {
        return PaymentProviderCode.SANDBOX;
    }

    @Override
    public PaymentSessionResult createPaymentSession(
            Order order,
            PaymentTransaction transaction,
            String clientPlatform,
            Instant expiresAt
    ) {
        ensureSandboxEnabled();
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        String sessionId = "sbx_sess_" + HexFormat.of().formatHex(bytes);
        String checkoutUrl = "/payments/sandbox/" + sessionId;
        return new PaymentSessionResult(sessionId, checkoutUrl);
    }

    public SignedSandboxWebhook buildSignedWebhook(
            PaymentTransaction transaction,
            boolean success,
            String failureReason
    ) {
        ensureSandboxEnabled();
        String eventId = "sbx_evt_" + UUID.randomUUID();
        String providerTxnId = "sbx_txn_" + UUID.randomUUID().toString().substring(0, 12);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("eventType", success ? "PAYMENT_SUCCEEDED" : "PAYMENT_FAILED");
        payload.put("sessionId", transaction.getProviderSessionId());
        payload.put("providerTransactionId", providerTxnId);
        payload.put("orderId", transaction.getOrderId().toString());
        payload.put("amountCents", transaction.getAmountCents());
        payload.put("currency", transaction.getCurrency());
        payload.put("success", success);
        payload.put("failureCode", success ? null : "SANDBOX_CARD_DECLINED");
        payload.put("failureMessage", success ? null : sanitizeFailure(failureReason));

        String rawBody;
        try {
            rawBody = objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize sandbox webhook payload", ex);
        }
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String signature = computeSignatureHex(timestamp, rawBody);
        return new SignedSandboxWebhook(rawBody, signature, timestamp);
    }

    @Override
    public VerifiedWebhookEvent verifyAndParseWebhook(
            String rawBody,
            Map<String, String> headers,
            Map<String, String> queryParams
    ) {
        ensureSandboxEnabled();
        String providedSig = findHeaderIgnoreCase(headers, SIGNATURE_HEADER);
        String providedTs = findHeaderIgnoreCase(headers, TIMESTAMP_HEADER);
        if (providedSig == null || providedSig.isBlank() || providedTs == null || providedTs.isBlank()) {
            throw invalidSignature("Missing webhook signature or timestamp.");
        }

        long tsEpochSeconds;
        try {
            tsEpochSeconds = Long.parseLong(providedTs.trim());
        } catch (NumberFormatException ex) {
            throw invalidSignature("Invalid webhook timestamp format.");
        }

        long nowEpoch = Instant.now().getEpochSecond();
        if (Math.abs(nowEpoch - tsEpochSeconds) > properties.webhookMaxSkewSeconds()) {
            throw invalidSignature("Webhook timestamp outside allowed skew window.");
        }

        String normalizedProvided = providedSig.trim().toLowerCase(Locale.ROOT);
        if (normalizedProvided.startsWith("sha256=")) {
            normalizedProvided = normalizedProvided.substring(7);
        }
        String expectedSig = computeSignatureHex(providedTs.trim(), rawBody == null ? "" : rawBody);
        if (!MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                normalizedProvided.getBytes(StandardCharsets.UTF_8)
        )) {
            throw invalidSignature("Webhook signature verification failed.");
        }

        return parseEvent(rawBody);
    }

    @Override
    public RefundResult refund(PaymentTransaction transaction, BigDecimal amount, String reason) {
        ensureSandboxEnabled();
        return new RefundResult(
                true,
                "sbx_ref_" + UUID.randomUUID().toString().substring(0, 12),
                "Sandbox instant refund completed."
        );
    }

    public String computeSignatureHex(String timestamp, String rawBody) {
        String signedContent = timestamp + "." + rawBody;
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(signingSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALG));
            byte[] digest = mac.doFinal(signedContent.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 initialization failed", ex);
        }
    }

    public void ensureSandboxEnabled() {
        if (!properties.sandboxEnabled()) {
            throw new AppException("SANDBOX_DISABLED", "Payment sandbox is disabled.", HttpStatus.NOT_FOUND);
        }
    }

    private VerifiedWebhookEvent parseEvent(String rawBody) {
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            String eventId = textOrNull(root, "eventId");
            String eventType = textOrNull(root, "eventType");
            String sessionId = textOrNull(root, "sessionId");
            String providerTxnId = textOrNull(root, "providerTransactionId");
            String orderIdRaw = textOrNull(root, "orderId");
            UUID orderId = orderIdRaw != null ? UUID.fromString(orderIdRaw) : null;
            if (eventId == null || eventId.isBlank() || !root.has("amountCents") || !root.has("currency")) {
                throw new AppException("INVALID_WEBHOOK_PAYLOAD", "Webhook payload missing required fields.", HttpStatus.BAD_REQUEST);
            }
            long amountCents = root.get("amountCents").asLong();
            String currency = root.get("currency").asText("EGP");
            boolean success = root.path("success").asBoolean(false);
            String failureCode = textOrNull(root, "failureCode");
            String failureMessage = textOrNull(root, "failureMessage");
            return new VerifiedWebhookEvent(
                    eventId,
                    eventType != null ? eventType : (success ? "PAYMENT_SUCCEEDED" : "PAYMENT_FAILED"),
                    sessionId,
                    providerTxnId,
                    orderId,
                    amountCents,
                    currency,
                    success,
                    failureCode,
                    failureMessage
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException("INVALID_WEBHOOK_PAYLOAD", "Malformed webhook payload.", HttpStatus.BAD_REQUEST);
        }
    }

    private static String sanitizeFailure(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Card declined by issuing bank (sandbox simulation).";
        }
        String trimmed = raw.trim();
        return trimmed.length() > 250 ? trimmed.substring(0, 250) : trimmed;
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child == null || child.isNull()) ? null : child.asText();
    }

    private static String findHeaderIgnoreCase(Map<String, String> headers, String name) {
        if (headers == null) {
            return null;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static AppException invalidSignature(String message) {
        return new AppException("INVALID_WEBHOOK_SIGNATURE", message, HttpStatus.UNAUTHORIZED);
    }

    public record SignedSandboxWebhook(
            String rawBody,
            String signatureHex,
            String timestampEpochSeconds
    ) {
    }
}
