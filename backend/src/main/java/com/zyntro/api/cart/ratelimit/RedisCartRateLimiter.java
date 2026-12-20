package com.zyntro.api.cart.ratelimit;

import com.zyntro.api.cart.config.CartProperties;
import com.zyntro.api.common.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisCartRateLimiter implements CartRateLimiter {

    private static final String KEY_PREFIX = "zyntro:rl:cart:";
    private static final long DEFAULT_MAX_REQUESTS_PER_MINUTE = 60L;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final StringRedisTemplate redisTemplate;
    private final ObjectProvider<CartProperties> cartPropertiesProvider;

    @Override
    public void checkAndConsume(String clientIp) {
        String key = KEY_PREFIX + (clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim());
        CartProperties props = cartPropertiesProvider.getIfAvailable();
        long maxPerMinute = props != null ? props.rateLimitPerMinute() : DEFAULT_MAX_REQUESTS_PER_MINUTE;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, WINDOW);
            }
            if (count != null && count > maxPerMinute) {
                throw new AppException(
                        "RATE_LIMIT_EXCEEDED",
                        "Too many cart requests. Please wait a moment and try again.",
                        HttpStatus.TOO_MANY_REQUESTS
                );
            }
        } catch (DataAccessException ex) {
            log.debug("Redis cart rate limiter skipped due to error: {}", ex.getMessage());
        }
    }
}
