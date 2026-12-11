package com.zyntro.api.storefront.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.storefront.config.StorefrontCacheProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisStorefrontCacheService implements StorefrontCacheService {

    public static final String HOMEPAGE_KEY_PREFIX = "zyntro:homepage:v1:";
    public static final String MEGAMENU_KEY_PREFIX = "zyntro:megamenu:v1:";
    private static final String LOCK_PREFIX = "zyntro:lock:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final StorefrontCacheProperties cacheProperties;

    @Override
    public <T> T getOrLoad(
            String key,
            TypeReference<T> typeRef,
            Duration defaultTtl,
            Supplier<T> loader,
            Function<T, Duration> ttlCapCalculator
    ) {
        T cached = tryRead(key, typeRef);
        if (cached != null) {
            return cached;
        }

        String lockKey = LOCK_PREFIX + key;
        boolean acquiredLock = tryAcquireLock(lockKey);
        if (!acquiredLock) {
            sleepBriefly();
            T afterWait = tryRead(key, typeRef);
            if (afterWait != null) {
                return afterWait;
            }
        }

        try {
            T loaded = loader.get();
            Duration effectiveTtl = computeEffectiveTtl(defaultTtl, ttlCapCalculator.apply(loaded));
            if (effectiveTtl != null && !effectiveTtl.isNegative() && !effectiveTtl.isZero()) {
                tryWrite(key, loaded, effectiveTtl);
            }
            return loaded;
        } finally {
            if (acquiredLock) {
                tryReleaseLock(lockKey);
            }
        }
    }

    @Override
    public void evictAll() {
        try {
            redisTemplate.delete(List.of(
                    HOMEPAGE_KEY_PREFIX + "en",
                    HOMEPAGE_KEY_PREFIX + "ar",
                    MEGAMENU_KEY_PREFIX + "en",
                    MEGAMENU_KEY_PREFIX + "ar"
            ));
        } catch (RuntimeException ex) {
            log.warn("Failed to evict storefront Redis cache keys: {}", ex.getMessage());
        }
    }

    private <T> T tryRead(String key, TypeReference<T> typeRef) {
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return objectMapper.readValue(raw, typeRef);
        } catch (Exception ex) {
            log.warn("Redis read failed for key '{}', falling back to DB: {}", key, ex.getMessage());
            return null;
        }
    }

    private <T> void tryWrite(String key, T value, Duration ttl) {
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(key, json, ttl);
        } catch (Exception ex) {
            log.warn("Redis write failed for key '{}': {}", key, ex.getMessage());
        }
    }

    private boolean tryAcquireLock(String lockKey) {
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(
                    lockKey, "1", Duration.ofSeconds(Math.max(1, cacheProperties.lockTtlSeconds()))
            );
            return Boolean.TRUE.equals(acquired);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private void tryReleaseLock(String lockKey) {
        try {
            redisTemplate.delete(lockKey);
        } catch (RuntimeException ignored) {
        }
    }

    private Duration computeEffectiveTtl(Duration defaultTtl, Duration cap) {
        Duration base = defaultTtl;
        if (cap != null && !cap.isNegative() && cap.compareTo(base) < 0) {
            base = cap;
        }
        int maxJitter = Math.max(0, cacheProperties.jitterMaxSeconds());
        if (maxJitter > 0 && base.getSeconds() > maxJitter) {
            long jitter = ThreadLocalRandom.current().nextLong(0, maxJitter + 1L);
            base = base.minusSeconds(jitter);
        }
        return base.isNegative() ? Duration.ZERO : base;
    }

    private void sleepBriefly() {
        try {
            Thread.sleep(60);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
