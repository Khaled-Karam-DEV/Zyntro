package com.zyntro.api.delivery.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.delivery.config.DeliveryCacheProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Bounded Redis cache for delivery reference data (zones and branches per locale).
 * Always falls back gracefully to PostgreSQL on Redis connectivity or serialization errors.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisDeliveryCacheService implements DeliveryCacheService {

    private static final String KEY_PREFIX = "zyntro:delivery:v1:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final DeliveryCacheProperties cacheProperties;

    @Override
    public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
        String key = KEY_PREFIX + keySuffix;
        T cached = tryRead(key, typeRef);
        if (cached != null) {
            return cached;
        }
        T loaded = loader.get();
        if (loaded != null) {
            Duration ttl = Duration.ofSeconds(Math.max(60, cacheProperties.ttlSeconds()));
            tryWrite(key, loaded, ttl);
        }
        return loaded;
    }

    private <T> T tryRead(String key, TypeReference<T> typeRef) {
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return objectMapper.readValue(raw, typeRef);
        } catch (Exception ex) {
            log.warn("Redis delivery read failed for '{}', falling back to PostgreSQL: {}", key, ex.getMessage());
            return null;
        }
    }

    private <T> void tryWrite(String key, T value, Duration ttl) {
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(key, json, ttl);
        } catch (Exception ex) {
            log.warn("Redis delivery write failed for '{}': {}", key, ex.getMessage());
        }
    }
}
