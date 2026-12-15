package com.zyntro.api.review.ratelimit;

import java.util.UUID;

public interface ReviewRateLimiter {

    void checkAndConsume(UUID userId);
}
