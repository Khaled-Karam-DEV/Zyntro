package com.zyntro.api.verification.store;

import com.zyntro.api.verification.domain.OtpPurpose;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class RedisOtpStore implements OtpStore {

    private static final String KEY_PREFIX = "verification:otp:";
    private static final String FIELD_HASH = "hash";
    private static final String FIELD_ATTEMPTS = "attempts";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void save(OtpPurpose purpose, String phoneE164, String otpHash, Duration ttl) {
        String key = buildKey(purpose, phoneE164);
        HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
        hashOps.putAll(key, Map.of(
                FIELD_HASH, otpHash,
                FIELD_ATTEMPTS, "0"
        ));
        redisTemplate.expire(key, ttl);
    }

    @Override
    public Optional<OtpRecord> find(OtpPurpose purpose, String phoneE164) {
        String key = buildKey(purpose, phoneE164);
        HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
        Map<String, String> entries = hashOps.entries(key);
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
        Long updated = redisTemplate.opsForHash().increment(key, FIELD_ATTEMPTS, 1L);
        return updated == null ? 1L : updated;
    }

    @Override
    public void delete(OtpPurpose purpose, String phoneE164) {
        redisTemplate.delete(buildKey(purpose, phoneE164));
    }

    private static String buildKey(OtpPurpose purpose, String phoneE164) {
        return KEY_PREFIX + purpose.name() + ":" + phoneE164;
    }
}
