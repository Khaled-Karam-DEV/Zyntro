package com.zyntro.api.payment.ratelimit;

import com.zyntro.api.common.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisWebhookRateLimiter implements WebhookRateLimiter {

    private static final String KEY_PREFIX = "zyntro:rl:webhook:";
    private static final long MAX_REQUESTS_PER_MINUTE = 120L;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final StringRedisTemplate redisTemplate;

    @Override
    public void checkAndConsume(String clientIp) {
        String key = KEY_PREFIX + (clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim());
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, WINDOW);
            }
            if (count != null && count > MAX_REQUESTS_PER_MINUTE) {
                throw new AppException(
                        "RATE_LIMIT_EXCEEDED",
                        "Too many webhook requests.",
                        HttpStatus.TOO_MANY_REQUESTS
                );
            }
        } catch (DataAccessException ex) {
            log.debug("Redis webhook rate limiter skipped due to error: {}", ex.getMessage());
        }
    }
}
