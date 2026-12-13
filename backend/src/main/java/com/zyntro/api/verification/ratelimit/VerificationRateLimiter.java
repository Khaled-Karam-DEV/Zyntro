package com.zyntro.api.verification.ratelimit;

public interface VerificationRateLimiter {

    void checkAndConsume(String channel, String identifier);

    void recordSend(String channel, String identifier);

    default void checkIpLimit(String channel, String clientIp) {
        // Optional per-IP guard
    }
}
