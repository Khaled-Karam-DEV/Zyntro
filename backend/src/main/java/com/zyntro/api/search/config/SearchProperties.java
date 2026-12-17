package com.zyntro.api.search.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.search")
public record SearchProperties(
        boolean enabled,
        String baseUrl,
        String apiKey,
        String collectionAlias,
        int connectTimeoutMs,
        int readTimeoutMs,
        boolean bootstrapEnabled,
        RateLimit rateLimit
) {
    public SearchProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "http://localhost:8108";
        } else {
            baseUrl = baseUrl.trim().replaceAll("/+$", "");
        }
        apiKey = apiKey == null ? "" : apiKey.trim();
        if (collectionAlias == null || collectionAlias.isBlank()) {
            collectionAlias = "zyntro_products";
        } else {
            collectionAlias = collectionAlias.trim();
        }
        if (connectTimeoutMs <= 0) {
            connectTimeoutMs = 2000;
        }
        if (readTimeoutMs <= 0) {
            readTimeoutMs = 5000;
        }
        if (rateLimit == null) {
            rateLimit = new RateLimit(120, 180);
        }
    }

    public boolean isConfigured() {
        return enabled && !baseUrl.isBlank() && !apiKey.isBlank();
    }

    public record RateLimit(int searchPerMinute, int suggestPerMinute) {
        public RateLimit {
            if (searchPerMinute <= 0) {
                searchPerMinute = 120;
            }
            if (suggestPerMinute <= 0) {
                suggestPerMinute = 180;
            }
        }
    }
}
