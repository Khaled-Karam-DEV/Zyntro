package com.zyntro.api.catalog.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.catalog.config.CatalogCacheProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Redis catalog cache using an atomic generation counter so admin writes invalidate
 * every locale/category/brand projection in O(1) without scanning Redis keys.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisCatalogCacheService implements CatalogCacheService {

    static final String GENERATION_KEY = "zyntro:catalog:v1:gen";
    private static final String KEY_PREFIX = "zyntro:catalog:v1:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final CatalogCacheProperties cacheProperties;

    @Override
    public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
        String key = buildKey(keySuffix);
        if (key != null) {
            T cached = tryRead(key, typeRef);
            if (cached != null) {
                return cached;
            }
        }

        T loaded = loader.get();
        if (key != null && loaded != null) {
            Duration ttl = Duration.ofSeconds(Math.max(30, cacheProperties.ttlSeconds()));
            tryWrite(key, loaded, ttl);
        }
        return loaded;
    }

    @Override
    public void evictAll() {
        try {
            redisTemplate.opsForValue().increment(GENERATION_KEY);
        } catch (RuntimeException ex) {
            log.warn("Failed to increment catalog cache generation key: {}", ex.getMessage());
        }
    }

    private String buildKey(String keySuffix) {
        try {
            String gen = redisTemplate.opsForValue().get(GENERATION_KEY);
            String effectiveGen = (gen == null || gen.isBlank()) ? "0" : gen.trim();
            return KEY_PREFIX + effectiveGen + ":" + keySuffix;
        } catch (RuntimeException ex) {
            log.warn("Redis catalog generation lookup failed, falling back to MongoDB: {}", ex.getMessage());
            return null;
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
            log.warn("Redis catalog read failed for '{}', falling back to MongoDB: {}", key, ex.getMessage());
            return null;
        }
    }

    private <T> void tryWrite(String key, T value, Duration ttl) {
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(key, json, ttl);
        } catch (Exception ex) {
            log.warn("Redis catalog write failed for '{}': {}", key, ex.getMessage());
        }
    }
}
