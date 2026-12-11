package com.zyntro.api.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.security.rate-limit")
public record RateLimitProperties(
        int maxLoginAttempts,
        int lockoutMinutes
) {
}
