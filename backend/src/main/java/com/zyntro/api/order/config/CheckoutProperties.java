package com.zyntro.api.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "zyntro.checkout")
public record CheckoutProperties(Cod cod) {

    public CheckoutProperties {
        if (cod == null) {
            cod = new Cod(false, new BigDecimal("150000.00"));
        }
    }

    public record Cod(
            boolean requireVerifiedPhone,
            BigDecimal maxOrderTotal
    ) {
        public Cod {
            if (maxOrderTotal == null || maxOrderTotal.compareTo(BigDecimal.ZERO) <= 0) {
                maxOrderTotal = new BigDecimal("150000.00");
            }
        }
    }
}
