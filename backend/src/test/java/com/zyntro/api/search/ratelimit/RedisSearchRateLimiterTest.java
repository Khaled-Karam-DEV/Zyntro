package com.zyntro.api.search.ratelimit;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.search.config.SearchProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RedisSearchRateLimiterTest {

    @SuppressWarnings("unchecked")
    @Test
    void enforcesIpLimitAndFailsOpenWhenRedisUnavailable() {
        SearchProperties props = new SearchProperties(
                true, "http://localhost:8108", "key", "zyntro_products", 1000, 2000, true,
                new SearchProperties.RateLimit(3, 5)
        );
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        RedisSearchRateLimiter limiter = new RedisSearchRateLimiter(props, redis);

        when(redis.execute(any(RedisScript.class), anyList(), any())).thenReturn(3L);
        assertDoesNotThrow(() -> limiter.checkIpLimit("search", "127.0.0.1"));

        when(redis.execute(any(RedisScript.class), anyList(), any())).thenReturn(4L);
        AppException ex = assertThrows(AppException.class, () -> limiter.checkIpLimit("search", "127.0.0.1"));
        assertEquals("SEARCH_RATE_LIMITED", ex.getErrorCode());

        when(redis.execute(any(RedisScript.class), anyList(), any())).thenThrow(new RedisConnectionFailureException("down"));
        assertDoesNotThrow(() -> limiter.checkIpLimit("suggest", "127.0.0.1"));
    }
}
