package com.zyntro.api.review.ratelimit;

import com.zyntro.api.common.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/** Limits review write velocity per user in Redis (max 10 writes per 15 minutes), failing open if Redis is down. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisReviewRateLimiter implements ReviewRateLimiter {

    private static final String KEY_PREFIX = "zyntro:rl:review:";
    private static final int MAX_WRITES_PER_WINDOW = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final StringRedisTemplate redisTemplate;

    @Override
    public void checkAndConsume(UUID userId) {
        if (userId == null) {
            return;
        }
        String key = KEY_PREFIX + userId;
        Long count;
        try {
            count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, WINDOW);
            }
        } catch (RuntimeException ex) {
            log.warn("Redis review rate limiter unavailable, allowing request: {}", ex.getMessage());
            return;
        }

        if (count != null && count > MAX_WRITES_PER_WINDOW) {
            throw new AppException(
                    "REVIEW_RATE_LIMITED",
                    "Too many review updates submitted. Please try again in a few minutes.",
                    HttpStatus.TOO_MANY_REQUESTS
            );
        }
    }
}
