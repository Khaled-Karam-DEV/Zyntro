package com.zyntro.api.verification.ratelimit;

public interface VerificationRateLimiter {

    void checkAndConsume(String channel, String identifier);
}
