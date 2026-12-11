package com.zyntro.api.verification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.verification")
public record VerificationProperties(
        boolean requireEmailVerificationOnLogin,
        Otp otp,
        Token token,
        RateLimit rateLimit
) {
    public record Otp(int length, long ttlSeconds, int maxAttempts) {
    }

    public record Token(int ttlMinutes) {
    }

    public record RateLimit(long cooldownSeconds, long maxRequestsPerWindow, long windowMinutes) {
    }
}
