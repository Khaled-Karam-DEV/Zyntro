package com.zyntro.api.auth.security;

import com.zyntro.api.auth.config.RateLimitProperties;
import com.zyntro.api.common.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisLoginAttemptService implements LoginAttemptService {

    private static final String KEY_PREFIX = "auth:login:attempts:";

    private static final DefaultRedisScript<Long> RECORD_FAILURE_SCRIPT = new DefaultRedisScript<>(
            """
            local count = redis.call('INCR', KEYS[1])
            redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1]))
            return count
            """,
            Long.class
    );

    private final StringRedisTemplate redisTemplate;
    private final RateLimitProperties rateLimitProperties;

    @Override
    public void assertNotLocked(String key) {
        String rawCount;
        try {
            rawCount = redisTemplate.opsForValue().get(KEY_PREFIX + key);
        } catch (DataAccessException ex) {
            log.error("Redis login attempt check failed: {}", ex.getMessage());
            throw new AppException(
                    "SERVICE_UNAVAILABLE",
                    "Authentication service is temporarily unavailable. Please try again.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
        if (rawCount == null) {
            return;
        }
        try {
            int attempts = Integer.parseInt(rawCount);
            if (attempts >= rateLimitProperties.maxLoginAttempts()) {
                throw new AppException(
                        "ACCOUNT_LOCKED",
                        "Too many failed login attempts. Please try again in "
                                + rateLimitProperties.lockoutMinutes() + " minutes.",
                        HttpStatus.TOO_MANY_REQUESTS
                );
            }
        } catch (NumberFormatException ignored) {
            redisTemplate.delete(KEY_PREFIX + key);
        }
    }

    @Override
    public void recordFailure(String key) {
        String redisKey = KEY_PREFIX + key;
        long lockoutSeconds = Math.max(60L, Duration.ofMinutes(rateLimitProperties.lockoutMinutes()).getSeconds());
        try {
            redisTemplate.execute(RECORD_FAILURE_SCRIPT, List.of(redisKey), String.valueOf(lockoutSeconds));
        } catch (DataAccessException ex) {
            log.error("Redis login failure recording failed: {}", ex.getMessage());
        }
    }

    @Override
    public void recordSuccess(String key) {
        try {
            redisTemplate.delete(KEY_PREFIX + key);
        } catch (DataAccessException ex) {
            log.warn("Redis login failure clear failed: {}", ex.getMessage());
        }
    }
}
