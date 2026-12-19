package com.zyntro.api.payment.ratelimit;

public interface WebhookRateLimiter {
    void checkAndConsume(String clientIp);
}
