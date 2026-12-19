package com.zyntro.api.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.payment")
public record PaymentProperties(
        String provider,
        boolean sandboxEnabled,
        String sandboxWebhookSecret,
        int reservationMinutes,
        long webhookMaxSkewSeconds,
        boolean reaperEnabled,
        long reaperIntervalMs,
        long plansCacheTtlSeconds,
        boolean offersBootstrapEnabled,
        Paymob paymob
) {
    public PaymentProperties {
        provider = (provider == null || provider.isBlank()) ? "sandbox" : provider.trim().toLowerCase();
        reservationMinutes = reservationMinutes <= 0 ? 15 : reservationMinutes;
        webhookMaxSkewSeconds = webhookMaxSkewSeconds <= 0 ? 300L : webhookMaxSkewSeconds;
        reaperIntervalMs = reaperIntervalMs <= 0 ? 60000L : reaperIntervalMs;
        plansCacheTtlSeconds = plansCacheTtlSeconds <= 0 ? 1800L : plansCacheTtlSeconds;
        if (paymob == null) {
            paymob = new Paymob("https://accept.paymob.com", "", "", "", "", 0, 0);
        }
    }

    public record Paymob(
            String baseUrl,
            String apiKey,
            String secretKey,
            String publicKey,
            String hmacSecret,
            int cardIntegrationId,
            int installmentIntegrationId
    ) {
        public Paymob {
            baseUrl = (baseUrl == null || baseUrl.isBlank()) ? "https://accept.paymob.com" : baseUrl.trim();
        }
    }
}
