package com.zyntro.api.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ZyntroMetricsTest {

    @SuppressWarnings("unchecked")
    @Test
    void recordsBoundedLowCardinalityCounters() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ObjectProvider<io.micrometer.core.instrument.MeterRegistry> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(registry);

        ZyntroMetrics metrics = new ZyntroMetrics(provider);
        metrics.recordOrderCheckout("CARD", "success");
        metrics.recordOrderCheckout("unknown-method-1234", "weird-outcome");
        metrics.recordPaymentWebhook("PAYMOB", "PROCESSED");
        metrics.recordSearchQuery("typesense");
        metrics.recordMediaUpload("proxy", "rejected");

        assertEquals(1.0, registry.counter("zyntro_orders_checkout_total", "payment_method", "card", "outcome", "success").count());
        assertEquals(1.0, registry.counter("zyntro_orders_checkout_total", "payment_method", "other", "outcome", "error").count());
        assertEquals(1.0, registry.counter("zyntro_payments_webhook_total", "provider", "paymob", "outcome", "processed").count());
        assertEquals(1.0, registry.counter("zyntro_search_queries_total", "engine", "typesense").count());
        assertEquals(1.0, registry.counter("zyntro_media_uploads_total", "mode", "proxy", "outcome", "rejected").count());
    }
}
