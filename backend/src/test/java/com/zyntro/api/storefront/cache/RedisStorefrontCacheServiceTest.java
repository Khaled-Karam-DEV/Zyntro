package com.zyntro.api.storefront.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.storefront.config.StorefrontCacheProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisStorefrontCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    private RedisStorefrontCacheService cacheService;

    @BeforeEach
    void setUp() {
        cacheService = new RedisStorefrontCacheService(
                redisTemplate,
                new ObjectMapper(),
                new StorefrontCacheProperties(300, 900, 5, 0)
        );
    }

    @Test
    void fallsBackToLoaderWhenRedisThrowsOnRead() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("zyntro:homepage:v1:en")).thenThrow(new RedisConnectionFailureException("Redis down"));
        when(valueOps.setIfAbsent(eq("zyntro:lock:zyntro:homepage:v1:en"), eq("1"), any(Duration.class)))
                .thenThrow(new RedisConnectionFailureException("Redis down"));

        String value = cacheService.getOrLoad(
                "zyntro:homepage:v1:en",
                new TypeReference<String>() {},
                Duration.ofSeconds(300),
                () -> "db-fallback",
                ignored -> null
        );

        assertThat(value).isEqualTo("db-fallback");
    }

    @Test
    void cachesLoadedValueWithCappedTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("zyntro:homepage:v1:en")).thenReturn(null);
        when(valueOps.setIfAbsent("zyntro:lock:zyntro:homepage:v1:en", "1", Duration.ofSeconds(5)))
                .thenReturn(true);

        String value = cacheService.getOrLoad(
                "zyntro:homepage:v1:en",
                new TypeReference<String>() {},
                Duration.ofSeconds(300),
                () -> "fresh",
                ignored -> Duration.ofSeconds(45)
        );

        assertThat(value).isEqualTo("fresh");
        verify(valueOps).set("zyntro:homepage:v1:en", "\"fresh\"", Duration.ofSeconds(45));
        verify(redisTemplate).delete("zyntro:lock:zyntro:homepage:v1:en");
    }
}
