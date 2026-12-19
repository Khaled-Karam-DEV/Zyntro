package com.zyntro.api.cart.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.cart")
public record CartProperties(
        int userTtlDays,
        int guestTtlDays,
        int maxItems,
        int maxQtyPerSku
) {
    public CartProperties {
        if (userTtlDays <= 0) userTtlDays = 30;
        if (guestTtlDays <= 0) guestTtlDays = 14;
        if (maxItems <= 0) maxItems = 25;
        if (maxQtyPerSku <= 0) maxQtyPerSku = 10;
    }
}
