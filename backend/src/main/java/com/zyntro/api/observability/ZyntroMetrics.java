package com.zyntro.api.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

@Component
public class ZyntroMetrics {

    private static final Set<String> PAYMENT_METHODS = Set.of("cod", "card", "installment", "other");
    private static final Set<String> CHECKOUT_OUTCOMES = Set.of("success", "price_changed", "out_of_stock", "error");
    private static final Set<String> WEBHOOK_PROVIDERS = Set.of("sandbox", "paymob", "other");
    private static final Set<String> WEBHOOK_OUTCOMES = Set.of("processed", "duplicate", "invalid_signature", "error");
    private static final Set<String> SEARCH_ENGINES = Set.of("typesense", "mongo_fallback", "other");
    private static final Set<String> MEDIA_MODES = Set.of("proxy", "presign", "other");
    private static final Set<String> MEDIA_OUTCOMES = Set.of("success", "rejected", "error");

    private final ObjectProvider<MeterRegistry> meterRegistryProvider;

    public ZyntroMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.meterRegistryProvider = meterRegistryProvider;
    }

    public void recordOrderCheckout(String paymentMethod, String outcome) {
        increment(
                "zyntro_orders_checkout_total",
                "payment_method", boundTag(paymentMethod, PAYMENT_METHODS, "other"),
                "outcome", boundTag(outcome, CHECKOUT_OUTCOMES, "error")
        );
    }

    public void recordPaymentWebhook(String provider, String outcome) {
        increment(
                "zyntro_payments_webhook_total",
                "provider", boundTag(provider, WEBHOOK_PROVIDERS, "other"),
                "outcome", boundTag(webhookNormalized(outcome), WEBHOOK_OUTCOMES, "error")
        );
    }

    public void recordSearchQuery(String engine) {
        increment(
                "zyntro_search_queries_total",
                "engine", boundTag(engine, SEARCH_ENGINES, "other")
        );
    }

    public void recordMediaUpload(String mode, String outcome) {
        increment(
                "zyntro_media_uploads_total",
                "mode", boundTag(mode, MEDIA_MODES, "other"),
                "outcome", boundTag(outcome, MEDIA_OUTCOMES, "error")
        );
    }

    private void increment(String metricName, String... tags) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry == null) {
            return;
        }
        Counter.builder(metricName)
                .tags(tags)
                .register(registry)
                .increment();
    }

    private String boundTag(String raw, Set<String> allowed, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : fallback;
    }

    private String webhookNormalized(String raw) {
        return raw == null ? null : raw.trim().toLowerCase(Locale.ROOT);
    }
}
