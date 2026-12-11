package com.zyntro.api.storefront.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.storefront.cache")
public record StorefrontCacheProperties(
        long homepageTtlSeconds,
        long megaMenuTtlSeconds,
        long lockTtlSeconds,
        int jitterMaxSeconds
) {
}
