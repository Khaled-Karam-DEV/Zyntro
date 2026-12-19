package com.zyntro.api.cart.ratelimit;

public interface CartRateLimiter {

    void checkAndConsume(String clientIp);
}
