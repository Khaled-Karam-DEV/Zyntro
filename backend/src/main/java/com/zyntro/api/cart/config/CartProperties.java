package com.zyntro.api.cart.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "zyntro.cart")
public record CartProperties(
        int userTtlDays,
        int guestTtlDays,
        int maxItems,
        int maxQtyPerSku,
        int rateLimitPerMinute
) {
    @ConstructorBinding
    public CartProperties {
        if (userTtlDays <= 0) userTtlDays = 30;
        if (guestTtlDays <= 0) guestTtlDays = 14;
        if (maxItems <= 0) maxItems = 25;
        if (maxQtyPerSku <= 0) maxQtyPerSku = 10;
        if (rateLimitPerMinute <= 0) rateLimitPerMinute = 60;
    }

    public CartProperties(int userTtlDays, int guestTtlDays, int maxItems, int maxQtyPerSku) {
        this(userTtlDays, guestTtlDays, maxItems, maxQtyPerSku, 60);
    }
}
