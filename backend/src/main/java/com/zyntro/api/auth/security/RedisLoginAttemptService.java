package com.zyntro.api.auth.security;

import com.zyntro.api.auth.config.RateLimitProperties;
import com.zyntro.api.common.exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class RedisLoginAttemptService implements LoginAttemptService {

    private static final String KEY_PREFIX = "auth:login:attempts:";

    private final StringRedisTemplate redisTemplate;
    private final RateLimitProperties rateLimitProperties;

    @Override
    public void assertNotLocked(String key) {
        String rawCount = redisTemplate.opsForValue().get(KEY_PREFIX + key);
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
        redisTemplate.opsForValue().increment(redisKey);
        redisTemplate.expire(redisKey, Duration.ofMinutes(rateLimitProperties.lockoutMinutes()));
    }

    @Override
    public void recordSuccess(String key) {
        redisTemplate.delete(KEY_PREFIX + key);
    }
}
