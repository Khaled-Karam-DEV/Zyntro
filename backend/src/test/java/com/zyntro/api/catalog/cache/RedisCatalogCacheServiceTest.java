package com.zyntro.api.catalog.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.catalog.config.CatalogCacheProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisCatalogCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    private RedisCatalogCacheService cacheService;

    @BeforeEach
    void setUp() {
        cacheService = new RedisCatalogCacheService(
                redisTemplate,
                new ObjectMapper(),
                new CatalogCacheProperties(600)
        );
    }

    @Test
    void cachesUnderGenerationKeyAndHitsOnSecondRead() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(RedisCatalogCacheService.GENERATION_KEY)).thenReturn("2");
        when(valueOps.get("zyntro:catalog:v1:2:tree:en")).thenReturn(null, "\"cached-tree\"");

        AtomicInteger loaderCalls = new AtomicInteger(0);
        String first = cacheService.getOrLoad(
                "tree:en",
                new TypeReference<String>() {},
                () -> {
                    loaderCalls.incrementAndGet();
                    return "cached-tree";
                }
        );
        String second = cacheService.getOrLoad(
                "tree:en",
                new TypeReference<String>() {},
                () -> {
                    loaderCalls.incrementAndGet();
                    return "should-not-run";
                }
        );

        assertEquals("cached-tree", first);
        assertEquals("cached-tree", second);
        assertEquals(1, loaderCalls.get());
        verify(valueOps).set("zyntro:catalog:v1:2:tree:en", "\"cached-tree\"", Duration.ofSeconds(600));
    }

    @Test
    void fallsBackToLoaderOnRedisOutageAndIncrementsGenerationOnEvict() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenThrow(new RedisConnectionFailureException("Redis down"));

        String value = cacheService.getOrLoad(
                "brands:en:all",
                new TypeReference<String>() {},
                () -> "mongo-fallback"
        );
        assertEquals("mongo-fallback", value);

        cacheService.evictAll();
        verify(valueOps).increment(eq(RedisCatalogCacheService.GENERATION_KEY));
    }
}
