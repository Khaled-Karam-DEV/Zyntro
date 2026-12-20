package com.zyntro.api.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "zyntro.security.jwt")
public record JwtProperties(
        String secret,
        long accessTokenExpirationMs,
        long refreshTokenExpirationMs,
        long rotationGraceWindowSeconds,
        boolean cookieSecure,
        String previousSecret
) {
    @ConstructorBinding
    public JwtProperties {
        previousSecret = previousSecret == null ? "" : previousSecret.trim();
    }

    public JwtProperties(
            String secret,
            long accessTokenExpirationMs,
            long refreshTokenExpirationMs,
            long rotationGraceWindowSeconds,
            boolean cookieSecure
    ) {
        this(secret, accessTokenExpirationMs, refreshTokenExpirationMs, rotationGraceWindowSeconds, cookieSecure, "");
    }
}
