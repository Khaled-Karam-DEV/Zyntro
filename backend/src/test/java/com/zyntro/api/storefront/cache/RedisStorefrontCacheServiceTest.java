package com.zyntro.api.storefront.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zyntro.api.storefront.config.StorefrontCacheProperties;
import com.zyntro.api.storefront.dto.HeroBannerDto;
import com.zyntro.api.storefront.dto.HomepageResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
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
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        cacheService = new RedisStorefrontCacheService(
                redisTemplate,
                mapper,
                new StorefrontCacheProperties(300, 900, 5, 0)
        );
    }

    @Test
    void fallsBackToLoaderWhenRedisThrowsOnRead() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("zyntro:homepage:v1:en")).thenThrow(new RedisConnectionFailureException("Redis down"));
        when(valueOps.setIfAbsent(eq("zyntro:lock:zyntro:homepage:v1:en"), anyString(), any(Duration.class)))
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
    void cachesLoadedValueWithCappedTtlAndReleasesLockViaLua() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("zyntro:homepage:v1:en")).thenReturn(null);
        when(valueOps.setIfAbsent(eq("zyntro:lock:zyntro:homepage:v1:en"), anyString(), eq(Duration.ofSeconds(5))))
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
        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of("zyntro:lock:zyntro:homepage:v1:en")), anyString());
    }

    @Test
    void serializesAndDeserializesHomepageResponseWithInstants() {
        HomepageResponse expected = new HomepageResponse(
                Instant.parse("2026-12-13T18:00:00Z"),
                "en",
                List.of(new HeroBannerDto(
                        UUID.randomUUID(), "Title", "Sub", "/hero.jpg", "Shop", "/categories", null, true
                )),
                List.of(),
                List.of()
        );

        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("zyntro:homepage:v1:en")).thenReturn(null);
        when(valueOps.setIfAbsent(eq("zyntro:lock:zyntro:homepage:v1:en"), anyString(), any(Duration.class)))
                .thenReturn(true);

        HomepageResponse loaded = cacheService.getOrLoad(
                "zyntro:homepage:v1:en",
                new TypeReference<HomepageResponse>() {},
                Duration.ofSeconds(300),
                () -> expected,
                ignored -> null
        );

        assertThat(loaded.locale()).isEqualTo("en");
        assertThat(loaded.banners()).hasSize(1);
        verify(valueOps).set(eq("zyntro:homepage:v1:en"), anyString(), eq(Duration.ofSeconds(300)));
    }

    @Test
    void evictAllDeletesAllLocaleKeys() {
        cacheService.evictAll();
        verify(redisTemplate).delete(anyList());
    }
}
