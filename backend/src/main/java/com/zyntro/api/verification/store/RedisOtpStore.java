package com.zyntro.api.verification.store;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.verification.domain.OtpPurpose;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisOtpStore implements OtpStore {

    private static final String KEY_PREFIX = "verification:otp:";
    private static final String FIELD_HASH = "hash";
    private static final String FIELD_ATTEMPTS = "attempts";

    private static final DefaultRedisScript<Long> SAVE_OTP_SCRIPT = new DefaultRedisScript<>(
            """
            redis.call('HSET', KEYS[1], 'hash', ARGV[1], 'attempts', '0')
            redis.call('EXPIRE', KEYS[1], tonumber(ARGV[2]))
            return 1
            """,
            Long.class
    );

    private final StringRedisTemplate redisTemplate;

    @Override
    public void save(OtpPurpose purpose, String phoneE164, String otpHash, Duration ttl) {
        String key = buildKey(purpose, phoneE164);
        long ttlSeconds = Math.max(1L, ttl.getSeconds());
        try {
            redisTemplate.execute(SAVE_OTP_SCRIPT, List.of(key), otpHash, String.valueOf(ttlSeconds));
        } catch (DataAccessException ex) {
            log.error("Redis OTP save failed: {}", ex.getMessage());
            throw new AppException(
                    "SERVICE_UNAVAILABLE",
                    "Verification service is temporarily unavailable. Please try again.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    @Override
    public Optional<OtpRecord> find(OtpPurpose purpose, String phoneE164) {
        String key = buildKey(purpose, phoneE164);
        Map<String, String> entries;
        try {
            HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
            entries = hashOps.entries(key);
        } catch (DataAccessException ex) {
            log.error("Redis OTP read failed: {}", ex.getMessage());
            throw new AppException(
                    "SERVICE_UNAVAILABLE",
                    "Verification service is temporarily unavailable. Please try again.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
        if (entries == null || entries.isEmpty()) {
            return Optional.empty();
        }
        String hash = entries.get(FIELD_HASH);
        if (hash == null || hash.isBlank()) {
            return Optional.empty();
        }
        int attempts = 0;
        String rawAttempts = entries.get(FIELD_ATTEMPTS);
        if (rawAttempts != null) {
            try {
                attempts = Integer.parseInt(rawAttempts);
            } catch (NumberFormatException ignored) {
                attempts = 0;
            }
        }
        return Optional.of(new OtpRecord(hash, attempts));
    }

    @Override
    public long incrementAttempts(OtpPurpose purpose, String phoneE164) {
        String key = buildKey(purpose, phoneE164);
        try {
            Long updated = redisTemplate.opsForHash().increment(key, FIELD_ATTEMPTS, 1L);
            return updated == null ? 1L : updated;
        } catch (DataAccessException ex) {
            log.error("Redis OTP increment failed: {}", ex.getMessage());
            throw new AppException(
                    "SERVICE_UNAVAILABLE",
                    "Verification service is temporarily unavailable. Please try again.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    @Override
    public void delete(OtpPurpose purpose, String phoneE164) {
        try {
            redisTemplate.delete(buildKey(purpose, phoneE164));
        } catch (DataAccessException ex) {
            log.warn("Redis OTP delete failed: {}", ex.getMessage());
        }
    }

    private static String buildKey(OtpPurpose purpose, String phoneE164) {
        return KEY_PREFIX + purpose.name() + ":" + phoneE164;
    }
}
