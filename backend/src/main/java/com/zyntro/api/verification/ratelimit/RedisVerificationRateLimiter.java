package com.zyntro.api.verification.ratelimit;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.verification.config.VerificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisVerificationRateLimiter implements VerificationRateLimiter {

    private static final String COOLDOWN_PREFIX = "verification:rl:cooldown:";
    private static final String WINDOW_PREFIX = "verification:rl:window:";
    private static final String IP_WINDOW_PREFIX = "verification:rl:ip:";
    private static final long MAX_IP_REQUESTS_PER_WINDOW = 20L;

    private static final DefaultRedisScript<Long> CONSUME_SCRIPT = new DefaultRedisScript<>(
            """
            redis.call('SET', KEYS[1], '1', 'EX', tonumber(ARGV[1]))
            local count = redis.call('INCR', KEYS[2])
            if count == 1 then
              redis.call('EXPIRE', KEYS[2], tonumber(ARGV[2]))
            end
            return count
            """,
            Long.class
    );

    private static final DefaultRedisScript<Long> INCR_WITH_TTL_SCRIPT = new DefaultRedisScript<>(
            """
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
              redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1]))
            end
            return count
            """,
            Long.class
    );

    private final StringRedisTemplate redisTemplate;
    private final VerificationProperties verificationProperties;

    @Override
    public void checkAndConsume(String channel, String identifier) {
        VerificationProperties.RateLimit rateLimit = verificationProperties.rateLimit();
        String suffix = channel + ":" + identifier;
        String cooldownKey = COOLDOWN_PREFIX + suffix;
        String windowKey = WINDOW_PREFIX + suffix;

        try {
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
        } catch (DataAccessException ex) {
            log.error("Redis rate limiter unavailable: {}", ex.getMessage());
            throw new AppException(
                    "SERVICE_UNAVAILABLE",
                    "Verification service is temporarily unavailable. Please try again.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    @Override
    public void recordSend(String channel, String identifier) {
        VerificationProperties.RateLimit rateLimit = verificationProperties.rateLimit();
        String suffix = channel + ":" + identifier;
        try {
            consume(COOLDOWN_PREFIX + suffix, WINDOW_PREFIX + suffix, rateLimit);
        } catch (DataAccessException ex) {
            log.error("Redis rate limiter recordSend failed: {}", ex.getMessage());
            throw new AppException(
                    "SERVICE_UNAVAILABLE",
                    "Verification service is temporarily unavailable. Please try again.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    @Override
    public void checkIpLimit(String channel, String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return;
        }
        VerificationProperties.RateLimit rateLimit = verificationProperties.rateLimit();
        String ipKey = IP_WINDOW_PREFIX + channel + ":" + clientIp;
        long windowSeconds = Math.max(60L, Duration.ofMinutes(rateLimit.windowMinutes()).getSeconds());
        try {
            Long count = redisTemplate.execute(
                    INCR_WITH_TTL_SCRIPT,
                    List.of(ipKey),
                    String.valueOf(windowSeconds)
            );
            if (count != null && count > MAX_IP_REQUESTS_PER_WINDOW) {
                throw new AppException(
                        "RATE_LIMIT_EXCEEDED",
                        "Too many requests from this IP. Please try again later.",
                        HttpStatus.TOO_MANY_REQUESTS
                );
            }
        } catch (DataAccessException ex) {
            log.error("Redis IP rate limit check failed: {}", ex.getMessage());
            throw new AppException(
                    "SERVICE_UNAVAILABLE",
                    "Verification service is temporarily unavailable. Please try again.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    private void consume(String cooldownKey, String windowKey, VerificationProperties.RateLimit rateLimit) {
        long cooldownSeconds = Math.max(1L, rateLimit.cooldownSeconds());
        long windowSeconds = Math.max(60L, Duration.ofMinutes(rateLimit.windowMinutes()).getSeconds());
        redisTemplate.execute(
                CONSUME_SCRIPT,
                List.of(cooldownKey, windowKey),
                String.valueOf(cooldownSeconds),
                String.valueOf(windowSeconds)
        );
    }
}
