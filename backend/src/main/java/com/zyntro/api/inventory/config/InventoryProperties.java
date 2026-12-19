package com.zyntro.api.inventory.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.inventory")
public record InventoryProperties(
        int lockTtlSeconds,
        boolean bootstrapEnabled
) {
    public InventoryProperties {
        if (lockTtlSeconds <= 0) {
            lockTtlSeconds = 10;
        }
    }
}
