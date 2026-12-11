package com.zyntro.api.verification.ratelimit;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.verification.config.VerificationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RedisVerificationRateLimiter implements VerificationRateLimiter {

    private static final String COOLDOWN_PREFIX = "verification:rl:cooldown:";
    private static final String WINDOW_PREFIX = "verification:rl:window:";

    private final StringRedisTemplate redisTemplate;
    private final VerificationProperties verificationProperties;

    @Override
    public void checkAndConsume(String channel, String identifier) {
        VerificationProperties.RateLimit rateLimit = verificationProperties.rateLimit();
        String suffix = channel + ":" + identifier;
        String cooldownKey = COOLDOWN_PREFIX + suffix;
        String windowKey = WINDOW_PREFIX + suffix;

        if (Boolean.TRUE.equals(redisTemplate.hasKey(cooldownKey))) {
            Long ttlSeconds = redisTemplate.getExpire(cooldownKey);
            long waitSeconds = (ttlSeconds != null && ttlSeconds > 0) ? ttlSeconds : rateLimit.cooldownSeconds();
            throw new AppException(
                    "RATE_LIMIT_COOLDOWN",
                    "Please wait " + waitSeconds + " seconds before requesting another code.",
                    HttpStatus.TOO_MANY_REQUESTS
            );
        }

        String rawCount = redisTemplate.opsForValue().get(windowKey);
        if (rawCount != null) {
            try {
                long count = Long.parseLong(rawCount);
                if (count >= rateLimit.maxRequestsPerWindow()) {
                    throw new AppException(
                            "RATE_LIMIT_EXCEEDED",
                            "Too many verification requests. Please try again in "
                                    + rateLimit.windowMinutes() + " minutes.",
                            HttpStatus.TOO_MANY_REQUESTS
                    );
                }
            } catch (NumberFormatException ignored) {
                redisTemplate.delete(windowKey);
            }
        }

        consume(cooldownKey, windowKey, rateLimit);
    }

    @Override
    public void recordSend(String channel, String identifier) {
        VerificationProperties.RateLimit rateLimit = verificationProperties.rateLimit();
        String suffix = channel + ":" + identifier;
        consume(COOLDOWN_PREFIX + suffix, WINDOW_PREFIX + suffix, rateLimit);
    }

    private void consume(String cooldownKey, String windowKey, VerificationProperties.RateLimit rateLimit) {
        redisTemplate.opsForValue().set(cooldownKey, "1", Duration.ofSeconds(rateLimit.cooldownSeconds()));
        Long updatedCount = redisTemplate.opsForValue().increment(windowKey);
        if (updatedCount != null && updatedCount == 1L) {
            redisTemplate.expire(windowKey, Duration.ofMinutes(rateLimit.windowMinutes()));
        }
    }
}
