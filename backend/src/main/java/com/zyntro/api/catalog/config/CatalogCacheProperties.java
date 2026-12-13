package com.zyntro.api.catalog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.catalog.cache")
public record CatalogCacheProperties(long ttlSeconds) {
}
