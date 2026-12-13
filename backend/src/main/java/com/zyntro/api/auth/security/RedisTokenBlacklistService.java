package com.zyntro.api.auth.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisTokenBlacklistService implements TokenBlacklistService {

    private static final String KEY_PREFIX = "auth:blacklist:";
    private static final String USER_VALID_AFTER_PREFIX = "auth:user:valid_after:";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void blacklist(String jti, Duration ttl) {
        if (jti == null || jti.isBlank() || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + jti, "1", ttl);
        } catch (DataAccessException ex) {
            log.error("Failed to blacklist token {}: {}", jti, ex.getMessage());
        }
    }

    @Override
    public boolean isBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(KEY_PREFIX + jti));
        } catch (DataAccessException ex) {
            log.error("Redis blacklist check failed (failing closed): {}", ex.getMessage());
            return true;
        }
    }

    @Override
    public void revokeAllUserTokensBefore(UUID userId, Instant cutoff, Duration ttl) {
        if (userId == null || cutoff == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(
                    USER_VALID_AFTER_PREFIX + userId,
                    String.valueOf(cutoff.toEpochMilli()),
                    ttl
            );
        } catch (DataAccessException ex) {
            log.error("Failed to record user token cutoff for {}: {}", userId, ex.getMessage());
        }
    }

    @Override
    public boolean isRevokedForUser(UUID userId, Instant issuedAt) {
        if (userId == null || issuedAt == null) {
            return false;
        }
        try {
            String rawCutoff = redisTemplate.opsForValue().get(USER_VALID_AFTER_PREFIX + userId);
            if (rawCutoff == null || rawCutoff.isBlank()) {
                return false;
            }
            long cutoffMillis = Long.parseLong(rawCutoff);
            return issuedAt.toEpochMilli() < cutoffMillis;
        } catch (NumberFormatException ex) {
            return false;
        } catch (DataAccessException ex) {
            log.error("Redis user revocation check failed (failing closed): {}", ex.getMessage());
            return true;
        }
    }
}
