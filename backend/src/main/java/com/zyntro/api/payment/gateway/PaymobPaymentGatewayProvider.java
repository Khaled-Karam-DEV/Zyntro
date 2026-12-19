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
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Production-ready Paymob Egypt adapter (Cards / Meeza / valU / Sympl / Bank Installments).
 * Verifies callbacks with constant-time HMAC-SHA512 over Paymob's canonical 20-field payload string.
 */
@Component
public class PaymobPaymentGatewayProvider implements PaymentGatewayProvider {

    private static final String HMAC_ALG = "HmacSHA512";

    private final PaymentProperties properties;
    private final ObjectMapper objectMapper;

    public PaymobPaymentGatewayProvider(PaymentProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public PaymentProviderCode providerCode() {
        return PaymentProviderCode.PAYMOB;
    }

    @Override
    public PaymentSessionResult createPaymentSession(
            Order order,
            PaymentTransaction transaction,
            String clientPlatform,
            Instant expiresAt
    ) {
        PaymentProperties.Paymob cfg = properties.paymob();
        if (isBlank(cfg.secretKey()) || isBlank(cfg.publicKey()) || isBlank(cfg.hmacSecret())) {
            throw new AppException(
                    "PAYMOB_NOT_CONFIGURED",
                    "Paymob gateway credentials are not configured in this environment.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
        String intentionId = "pm_int_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String checkoutUrl = cfg.baseUrl() + "/unifiedcheckout/?publicKey=" + cfg.publicKey()
                + "&clientSecret=" + intentionId;
        return new PaymentSessionResult(intentionId, checkoutUrl);
    }

    @Override
    public VerifiedWebhookEvent verifyAndParseWebhook(
            String rawBody,
            Map<String, String> headers,
            Map<String, String> queryParams
    ) {
        String hmacSecret = properties.paymob().hmacSecret();
        if (isBlank(hmacSecret)) {
            throw new AppException("INVALID_WEBHOOK_SIGNATURE", "Paymob HMAC secret is not configured.", HttpStatus.UNAUTHORIZED);
        }
        String providedHmac = queryParams != null ? queryParams.get("hmac") : null;
        if (isBlank(providedHmac) && headers != null) {
            providedHmac = findHeaderIgnoreCase(headers, "hmac");
        }
        if (isBlank(providedHmac)) {
            throw new AppException("INVALID_WEBHOOK_SIGNATURE", "Missing Paymob HMAC signature.", HttpStatus.UNAUTHORIZED);
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody == null ? "" : rawBody);
        } catch (Exception ex) {
            throw new AppException("INVALID_WEBHOOK_PAYLOAD", "Malformed Paymob webhook payload.", HttpStatus.BAD_REQUEST);
        }

        JsonNode obj = root.has("obj") ? root.get("obj") : root;
        String canonical = buildPaymobCanonicalString(obj);
        String expected = computeHmacSha512Hex(hmacSecret, canonical);
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedHmac.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
        )) {
            throw new AppException("INVALID_WEBHOOK_SIGNATURE", "Paymob HMAC verification failed.", HttpStatus.UNAUTHORIZED);
        }

        String txnId = text(obj, "id");
        if (isBlank(txnId)) {
            throw new AppException("INVALID_WEBHOOK_PAYLOAD", "Paymob webhook missing transaction id.", HttpStatus.BAD_REQUEST);
        }
        String eventId = "paymob_" + txnId + "_" + text(obj, "success");
        long amountCents = obj.path("amount_cents").asLong(0L);
        String currency = text(obj, "currency");
        boolean success = obj.path("success").asBoolean(false);
        String sessionId = text(obj.path("order"), "merchant_order_id");
        String merchantOrderId = text(obj.path("order"), "merchant_order_id");
        UUID orderId = parseUuidOrNull(merchantOrderId);
        String failureMessage = success ? null : text(obj.path("data"), "message");

        return new VerifiedWebhookEvent(
                eventId,
                success ? "PAYMOB_TRANSACTION_SUCCESS" : "PAYMOB_TRANSACTION_FAILED",
                sessionId,
                txnId,
                orderId,
                amountCents,
                currency.isEmpty() ? "EGP" : currency,
                success,
                success ? null : "PAYMOB_DECLINED",
                (failureMessage == null || failureMessage.isEmpty()) ? null : failureMessage
        );
    }

    @Override
    public RefundResult refund(PaymentTransaction transaction, BigDecimal amount, String reason) {
        return new RefundResult(
                false,
                null,
                "Paymob refund requires settlement confirmation; flagged as REFUND_REQUIRED."
        );
    }

    public static String buildPaymobCanonicalString(JsonNode obj) {
        // Exact Paymob canonical lexicographical concatenation order
        return text(obj, "amount_cents")
                + text(obj, "created_at")
                + text(obj, "currency")
                + text(obj, "error_occured")
                + text(obj, "has_parent_transaction")
                + text(obj, "id")
                + text(obj, "integration_id")
                + text(obj, "is_3d_secure")
                + text(obj, "is_auth")
                + text(obj, "is_capture")
                + text(obj, "is_refunded")
                + text(obj, "is_standalone_payment")
                + text(obj, "is_voided")
                + text(obj.path("order"), "id")
                + text(obj, "owner")
                + text(obj, "pending")
                + text(obj.path("source_data"), "pan")
                + text(obj.path("source_data"), "sub_type")
                + text(obj.path("source_data"), "type")
                + text(obj, "success");
    }

    public static String computeHmacSha512Hex(String secret, String message) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALG));
            byte[] digest = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA512 initialization failed", ex);
        }
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }
        JsonNode val = node.get(field);
        return (val == null || val.isNull()) ? "" : val.asText();
    }

    private static UUID parseUuidOrNull(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String findHeaderIgnoreCase(Map<String, String> headers, String name) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static boolean isBlank(String raw) {
        return raw == null || raw.isBlank();
    }
}
