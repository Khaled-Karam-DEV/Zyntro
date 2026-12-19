package com.zyntro.api.delivery.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.delivery.cache")
public record DeliveryCacheProperties(long ttlSeconds) {
}
